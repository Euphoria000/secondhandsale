package com.campus.service.impl;

import com.campus.exception.GlobalException;
import com.campus.pojo.GoodsOrder;
import com.campus.pojo.TradeDetail.Plan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SettlementServiceTest {
    private final LocalDateTime accepted=LocalDateTime.of(2026,12,30,21,0);

    @ParameterizedTest
    @CsvSource({"2000.00,1200.00,600.00,200.00","99.99,59.99,30.00,10.00","0.10,0.06,0.03,0.01","0.15,0.09,0.05,0.01","1.03,0.62,0.31,0.10"})
    void paymentFixesThreePositiveWaitingPlans(String total,String first,String second,String tail) {
        List<Plan> plans=SettlementService.allocate(new BigDecimal(total));
        assertEquals(List.of(1,2,3),plans.stream().map(Plan::stageNo).toList());
        assertEquals(List.of(60,30,10),plans.stream().map(Plan::ratio).toList());
        assertEquals(List.of(0,48,168),plans.stream().map(Plan::delayHours).toList());
        assertEquals(List.of(first,second,tail),plans.stream().map(p->p.amount().toPlainString()).toList());
        assertTrue(plans.stream().allMatch(p->p.status().equals("WAITING") && p.dueAt()==null && p.executedAt()==null));
    }

    @Test
    void amountsConserveEveryCentIncludingHalfUpTies() {
        assertThrows(GlobalException.class,()->SettlementService.allocate(new BigDecimal("0.09")));
        for (long cents=10;cents<10010;cents++) {
            BigDecimal price=BigDecimal.valueOf(cents,2);
            List<Plan> plans=SettlementService.allocate(price);
            assertTrue(plans.stream().allMatch(p->p.amount().signum()>0));
            assertEquals(price,plans.stream().map(Plan::amount).reduce(BigDecimal.ZERO,BigDecimal::add));
        }
    }

    private GoodsOrder retained() {
        GoodsOrder o=new GoodsOrder();
        o.setTradeStage("RETENTION");
        o.setAmount(new BigDecimal("100.00"));
        o.setHeldAmount(new BigDecimal("40.00"));
        o.setSettledAmount(new BigDecimal("60.00"));
        return o;
    }

    private List<Plan> schedule(boolean secondDone) {
        return SettlementService.allocate(new BigDecimal("100.00")).stream().map(p->{
            boolean executed=p.stageNo()==1 || (p.stageNo()==2 && secondDone);
            LocalDateTime due=accepted.plusHours(p.delayHours());
            return new Plan(p.stageNo(),p.ratio(),p.amount(),p.delayHours(),due,
                    executed ? "EXECUTED" : "PENDING",executed ? due : null);
        }).toList();
    }

    @Test
    void eachRequestTargetsExactlyOneStageAndOnlyDemoMayIgnoreTime() {
        var o=retained();
        assertThrows(GlobalException.class,()->SettlementService.verifyNext(o,schedule(false),3,accepted,true));
        assertThrows(GlobalException.class,()->SettlementService.verifyNext(o,schedule(false),2,accepted.plusHours(48).minusSeconds(1),false));
        assertEquals(2,SettlementService.verifyNext(o,schedule(false),2,accepted.plusHours(48),false).stageNo());
        assertEquals(2,SettlementService.verifyNext(o,schedule(false),2,accepted,true).stageNo());
        o.setHeldAmount(new BigDecimal("10.00"));
        o.setSettledAmount(new BigDecimal("90.00"));
        assertThrows(GlobalException.class,()->SettlementService.verifyNext(o,schedule(true),2,accepted,true));
        assertThrows(GlobalException.class,()->SettlementService.verifyNext(o,schedule(true),3,accepted.plusHours(167),false));
        assertEquals(3,SettlementService.verifyNext(o,schedule(true),3,accepted.plusHours(168),false).stageNo());
    }

    @Test
    void rejectMismatchedPlanOrUnbalancedPayment() {
        GoodsOrder o=retained();
        TradeJournal.checkBalance(o,o.getAmount());
        o.setHeldAmount(new BigDecimal("39.99"));
        assertThrows(GlobalException.class,()->SettlementService.verifyNext(o,schedule(false),2,accepted,true));
        assertThrows(GlobalException.class,()->TradeJournal.checkBalance(o,o.getAmount()));
        o.setHeldAmount(BigDecimal.ZERO);
        o.setSettledAmount(BigDecimal.ZERO);
        o.setTradeStage("CANCELLED");
        TradeJournal.checkBalance(o,BigDecimal.ZERO);
        assertThrows(GlobalException.class,()->TradeJournal.checkBalance(o,o.getAmount()));
    }
}
