package com.campus.service.impl;

import com.campus.exception.GlobalException;
import com.campus.mapper.GoodsInfoMapper;
import com.campus.mapper.GoodsOrderMapper;
import com.campus.pojo.CreateOrderDTO;
import com.campus.pojo.GoodsInfo;
import com.campus.pojo.GoodsOrder;
import com.campus.service.ProductInspectionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoodsOrderServiceImplTest {
    @Mock GoodsOrderMapper orders;
    @Mock GoodsInfoMapper goods;
    @Mock ProductInspectionService inspections;
    @Mock TradeJournal journal;
    private final ObjectMapper json=new ObjectMapper();
    private final LocalDateTime now=LocalDateTime.of(2026,12,30,9,0);
    private GoodsOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        service=new GoodsOrderServiceImpl(orders,goods,inspections,json,journal);
    }

    private CreateOrderDTO request(Integer type) {
        CreateOrderDTO dto = new CreateOrderDTO();
        dto.setGoodsId(7L);
        dto.setTradeType(type);
        return dto;
    }

    private GoodsInfo offer() {
        GoodsInfo item = new GoodsInfo();
        item.setGoodsId(7L);
        item.setUserId(2L);
        item.setPrice(new BigDecimal("99.99"));
        item.setTitle("二手手机");
        item.setDescription("原始说明");
        item.setImages("[]");
        item.setStatus(0);
        when(orders.lockGoods(7L)).thenReturn(item);
        return item;
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {1, -1, 2})
    void invalidTypeCannotReserve(Integer type) {
        GlobalException error = assertThrows(GlobalException.class, () -> service.createOrder(request(type), 3L));
        assertEquals(400,error.getCode().intValue());
        verifyNoInteractions(goods,orders,inspections,journal);
    }

    @Test
    void onlyAnIntegerCanBeBoundAsThePurchaseType() throws Exception {
        assertNull(json.readValue("{}", CreateOrderDTO.class).getTradeType());
        assertEquals(0,json.readValue("{\"tradeType\":0}",CreateOrderDTO.class).getTradeType().intValue());
        for (String input : List.of("0.5", "false", "\"0\"", "[]")) {
            assertThrows(JsonProcessingException.class,
                    () -> json.readValue("{\"tradeType\":" + input + "}", CreateOrderDTO.class));
        }
    }

    @ParameterizedTest
    @ValueSource(strings={"NONE","PENDING","REJECTED","VALID","EXPIRED","REVOKED"})
    void everyInspectionStatusUsesSameReservationAndImmutablePublicSummary(String status) throws Exception {
        GoodsInfo item=offer();
        when(goods.updateStatusCas(7L,4,0)).thenReturn(1);
        when(orders.now()).thenReturn(now);
        Map<String,Object> summary=new HashMap<>();
        summary.put("status",status);
        summary.put("versionNo",3);
        summary.put("fileUrl","/api/inspections/18/file");
        when(inspections.publicSummary(7L)).thenReturn(summary);
        when(orders.insert(any())).thenAnswer(call -> {
            call.getArgument(0, GoodsOrder.class).setOrderId(10L);
            return 1;
        });
        when(orders.insertSnapshot(eq(10L),same(item),anyString())).thenReturn(1);
        GoodsOrder result=service.createOrder(request(0),3L);
        assertEquals("WAIT_PAYMENT",result.getTradeStage());
        assertEquals(now.plusMinutes(30),result.getPayDeadline());
        assertEquals(new BigDecimal("99.99"),result.getAmount());
        assertEquals(0,result.getHeldAmount().signum());
        assertEquals(0,result.getSettledAmount().signum());
        assertEquals(0,result.getRefundedAmount().signum());
        assertEquals(5,result.getStatus().intValue());
        ArgumentCaptor<String> snapshot=ArgumentCaptor.forClass(String.class);
        InOrder trace=inOrder(orders,goods,inspections,journal);
        trace.verify(orders).lockGoods(7L);
        trace.verify(goods).updateStatusCas(7L,4,0);
        trace.verify(inspections).publicSummary(7L);
        trace.verify(orders).insert(result);
        trace.verify(orders).insertSnapshot(eq(10L),same(item),snapshot.capture());
        trace.verify(journal).created(result);
        verifyNoMoreInteractions(journal);
        assertFalse(json.readTree(snapshot.getValue()).has("fileUrl"));
        assertEquals(3,json.readTree(snapshot.getValue()).path("versionNo").asInt());
        summary.put("status","LATER_REVISION");
        assertEquals(status,json.readTree(snapshot.getValue()).path("status").asText());
    }

    @Test
    void selfPurchaseNeverLocksStock() {
        offer();
        assertEquals(400,assertThrows(GlobalException.class, () -> service.createOrder(request(0),2L)).getCode().intValue());
        verifyNoInteractions(goods,inspections,journal);
    }

    @Test
    void minimumAppliesBeforeReservation() {
        offer().setPrice(new BigDecimal("0.09"));
        assertEquals(400,assertThrows(GlobalException.class, () -> service.createOrder(request(0),3L)).getCode().intValue());
        verifyNoInteractions(goods,inspections,journal);
    }

    @Test
    void losingTheInventoryRaceSkipsOrderAndLedger() {
        offer();
        when(goods.updateStatusCas(7L,4,0)).thenReturn(0);
        assertEquals(409,assertThrows(GlobalException.class, () -> service.createOrder(request(0),3L)).getCode().intValue());
        verify(orders,never()).insert(any());
        verifyNoInteractions(inspections,journal);
    }
}
