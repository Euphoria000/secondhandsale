package com.campus.service.impl;

import com.campus.exception.GlobalException;
import com.campus.mapper.GoodsOrderMapper;
import com.campus.pojo.GoodsOrder;
import com.campus.pojo.TradeAction;
import com.campus.service.NotificationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TradeServiceTest {
    private final LocalDateTime now=LocalDateTime.of(2026,12,30,17,0);
    private final GoodsOrderMapper orders=mock(GoodsOrderMapper.class);
    private final SettlementService settlements=mock(SettlementService.class);
    private final TradeJournal journal=mock(TradeJournal.class);
    private final ObjectMapper json=new ObjectMapper();
    private final TradeService service=new TradeService(orders,mock(JdbcTemplate.class),json,settlements,journal,mock(NotificationService.class));

    private GoodsOrder at(String stage) {
        GoodsOrder o=new GoodsOrder();
        o.setOrderId(9L);
        o.setStatus(5);
        o.setSellerId(2L);
        o.setBuyerId(3L);
        o.setTradeStage(stage);
        o.setPayDeadline(now.plusMinutes(30));
        when(orders.now()).thenReturn(now);
        when(orders.lockOrder(9L)).thenReturn(o);
        return o;
    }

    @Test
    void rolesAndAllowedActionsAreStageSpecific() {
        var o=at("WAIT_PAYMENT");
        assertEquals("SELLER",TradeService.role(o,2L,true));
        assertEquals("BUYER",TradeService.role(o,3L,true));
        assertEquals("ADMIN",TradeService.role(o,4L,true));
        assertEquals(403,assertThrows(GlobalException.class,()->TradeService.role(o,4L,false)).getCode().intValue());
        assertEquals(List.of("PAY","CANCEL"),TradeService.actions("WAIT_PAYMENT","BUYER",false,false,false));
        assertTrue(TradeService.actions("WAIT_PAYMENT","BUYER",false,false,true).isEmpty());
        assertEquals(List.of("SHIP","CANCEL"),TradeService.actions("WAIT_SHIP","SELLER",false,false,false));
        assertEquals(List.of("SIGN"),TradeService.actions("SHIPPED","BUYER",false,false,false));
        assertEquals(List.of("ACCEPT"),TradeService.actions("SIGNED","BUYER",false,false,false));
        assertTrue(TradeService.actions("SIGNED","BUYER",true,true,false).isEmpty());
        assertTrue(TradeService.actions("RETENTION","ADMIN",false,false,false).isEmpty());
        assertTrue(TradeService.actions("RETENTION","ADMIN",true,true,false).isEmpty());
        assertEquals(List.of("DEMO_DUE"),TradeService.actions("RETENTION","ADMIN",true,false,false));
    }

    @Test
    void deadlineIncludesExactSecondAndCancelsInsteadOfCharging() {
        var o=at("WAIT_PAYMENT");
        o.setPayDeadline(now);
        assertFalse(TradeService.expired(o,now.minusSeconds(1)));
        assertTrue(TradeService.expired(o,now));
        assertFalse(service.apply(9L,3L,false,new TradeAction("PAY",null,null)));
        verify(settlements).cancel(o);
        verify(settlements,never()).pay(any(),any());
        verify(journal).save(eq(o),eq("WAIT_PAYMENT"),isNull(),eq("SYSTEM"),eq("TIMEOUT"),anyString());
    }

    @Test
    void shippingRequiresNumberAndSigningDoesNotReleaseFunds() {
        GoodsOrder o=at("WAIT_SHIP");
        for(String no:List.of("","  ","X Y","X\nY","A".repeat(65))) {
            assertThrows(GlobalException.class,()->service.apply(9L,2L,false,new TradeAction("SHIP",no,null)));
        }
        assertTrue(service.apply(9L,2L,false,new TradeAction("SHIP","  SF123  ",null)));
        assertEquals("SF123",o.getTrackingNo());
        assertEquals("SHIPPED",o.getTradeStage());
        assertThrows(GlobalException.class,()->service.apply(9L,3L,false,new TradeAction("ACCEPT",null,null)));
        assertTrue(service.apply(9L,3L,false,new TradeAction("SIGN",null,null)));
        assertEquals("SIGNED",o.getTradeStage());
        verifyNoInteractions(settlements);
    }

    @Test
    void expectedStageIsRequiredAndStrictlyTyped() {
        GoodsOrder o=at("RETENTION");
        ReflectionTestUtils.setField(service,"demo",true);
        for(String invalid:List.of("2.2","false","\"2\"")) {
            assertThrows(JsonProcessingException.class,()->json.readValue("{\"action\":\"DEMO_DUE\",\"expectedStageNo\":"+invalid+"}",TradeAction.class));
        }
        assertEquals(400,assertThrows(GlobalException.class,()->service.apply(9L,1L,true,new TradeAction("DEMO_DUE",null,null))).getCode().intValue());
        when(settlements.blocked(9L)).thenReturn(true);
        assertThrows(GlobalException.class,()->service.apply(9L,1L,true,new TradeAction("DEMO_DUE",null,2)));
        verify(settlements,never()).releaseNext(eq(o),anyInt(),any(),anyBoolean());
    }
}
