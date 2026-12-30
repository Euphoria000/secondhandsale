package com.campus.service.impl;

import com.campus.exception.GlobalException;
import com.campus.mapper.GoodsInfoMapper;
import com.campus.pojo.GoodsOrder;
import com.campus.pojo.GoodsStatus;
import com.campus.pojo.OrderStatus;
import com.campus.pojo.TradeDetail.Plan;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/** 仅在调用者持有订单行锁的事务内变更计划和资金。商品质检数据不参与结算。 */
@Service
@RequiredArgsConstructor
public class SettlementService {
    static final BigDecimal MIN_AMOUNT = new BigDecimal("0.10");
    private static final int STAGES = 3;
    private final JdbcTemplate db;
    private final GoodsInfoMapper goods;
    private final TradeJournal journal;

    static List<Plan> allocate(BigDecimal price) {
        if (price.compareTo(MIN_AMOUNT) < 0) throw new GlobalException(400,"订单金额低于 0.10 元");
        BigDecimal total = price.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal first = total.multiply(new BigDecimal("0.60")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal second = total.multiply(new BigDecimal("0.30")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal last = total.subtract(first).subtract(second);
        if (last.signum() <= 0) throw new GlobalException(409,"末期金额异常");
        return List.of(new Plan(1,60,first,0,null,"WAITING",null),
                new Plan(2,30,second,48,null,"WAITING",null),
                new Plan(3,10,last,168,null,"WAITING",null));
    }

    List<Plan> plans(long id) {
        return db.query("""
                SELECT stage_no,ratio,amount,delay_hours,due_at,status,executed_at
                FROM settlement_plan WHERE order_id=? ORDER BY stage_no
                """, (rs,n) -> new Plan(rs.getInt("stage_no"),rs.getInt("ratio"),rs.getBigDecimal("amount"),
                rs.getInt("delay_hours"),rs.getObject("due_at", LocalDateTime.class),rs.getString("status"),
                rs.getObject("executed_at", LocalDateTime.class)), id);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void pay(GoodsOrder o, LocalDateTime now) {
        long id = o.getOrderId();
        db.update("INSERT INTO payment_record(order_id,payment_no,amount,paid_at) VALUES(?,?,?,?)",
                id,"PAY-"+id,o.getAmount(),now);
        journal.post(o,"HOLD","HOLD",o.getAmount(),"PLATFORM",null,"模拟支付，全额冻结");
        for (Plan p : allocate(o.getAmount())) {
            db.update("""
                    INSERT INTO settlement_plan(order_id,stage_no,ratio,amount,delay_hours,status)
                    VALUES(?,?,?,?,?,?)
                    """, id,p.stageNo(),p.ratio(),p.amount(),p.delayHours(),p.status());
        }
        o.setHeldAmount(o.getAmount());
        o.setTradeStage("WAIT_SHIP");
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void cancel(GoodsOrder o) {
        changeInventory(o, GoodsStatus.ON_SALE);
        if ("WAIT_SHIP".equals(o.getTradeStage())) {
            if (db.update("UPDATE settlement_plan SET status='CANCELLED' WHERE order_id=? AND status='WAITING'",o.getOrderId()) != STAGES)
                throw new GlobalException(409,"结算计划已变化");
            journal.post(o,"REFUND","REFUND",o.getHeldAmount(),"BUYER",o.getBuyerId(),"发货前取消，模拟全额退款");
            o.setRefundedAmount(o.getHeldAmount());
            o.setHeldAmount(BigDecimal.ZERO);
            o.setTradeStage("REFUNDED");
        } else if ("WAIT_PAYMENT".equals(o.getTradeStage())) {
            o.setTradeStage("CANCELLED");
        } else {
            throw new GlobalException(409,"当前阶段不支持取消");
        }
        o.setStatus(OrderStatus.CANCELLED.getValue());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void accept(GoodsOrder o, LocalDateTime now) {
        int rows = db.update("""
                UPDATE settlement_plan SET due_at=TIMESTAMPADD(HOUR, delay_hours, ?),status='PENDING'
                WHERE order_id=? AND status='WAITING'
                """, now,o.getOrderId());
        if (rows != STAGES) throw new GlobalException(409,"等待验收的计划不完整");
        o.setAcceptedAt(now);
        o.setTradeStage("RETENTION");
        releaseNext(o,1,now,false);
    }

    // 需要当前读：即使此前读取过计划，也要复查最新待售后状态。
    private void checkAfterSale(long orderId) {
        if (!db.queryForList("""
                SELECT id FROM after_sale_case WHERE order_id=? AND decision='PENDING' LIMIT 1 FOR UPDATE
                """, Long.class,orderId).isEmpty()) {
            throw new GlobalException(409,"存在待处理售后，暂停放款");
        }
    }

    boolean blocked(long orderId) {
        return Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM after_sale_case WHERE order_id=? AND decision='PENDING')
                """, Boolean.class,orderId));
    }

    /** 一次只推进一期；无论是调度还是管理员模拟，均需携带选中时的期号。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseNext(GoodsOrder o, int expectedStageNo, LocalDateTime now, boolean simulate) {
        if (!"RETENTION".equals(o.getTradeStage()) || o.getAcceptedAt()==null)
            throw new GlobalException(409,"订单尚未验收或已结清");
        checkAfterSale(o.getOrderId());
        List<Plan> list = plans(o.getOrderId());
        Plan stage = verifyNext(o,list,expectedStageNo,now,simulate);
        int changed = db.update("""
                UPDATE settlement_plan SET status='EXECUTED',executed_at=?
                WHERE order_id=? AND stage_no=? AND status='PENDING'
                """, now,o.getOrderId(),stage.stageNo());
        if (changed != 1) throw new GlobalException(409,"本期已处理或已取消");
        journal.post(o,"STAGE-"+stage.stageNo(),"RELEASE",stage.amount(),"SELLER",o.getSellerId(),
                "第 "+stage.stageNo()+" 期结算（"+stage.ratio()+"%）");
        o.setHeldAmount(o.getHeldAmount().subtract(stage.amount()));
        o.setSettledAmount(o.getSettledAmount().add(stage.amount()));
        if (stage.stageNo() == STAGES) {
            changeInventory(o,GoodsStatus.SOLD);
            o.setSettlementDeadline(null);
            o.setTradeStage("COMPLETED");
            o.setStatus(OrderStatus.COMPLETED.getValue());
        } else {
            o.setSettlementDeadline(list.get(stage.stageNo()).dueAt());
        }
    }

    static Plan verifyNext(GoodsOrder o, List<Plan> plans, int expected, LocalDateTime now, boolean simulate) {
        if (plans.size()!=STAGES || expected<1 || expected>STAGES || (simulate && expected==1))
            throw new GlobalException(409,"无可执行的结算期次");
        BigDecimal released = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        for(int i=0;i<plans.size();i++) {
            Plan p=plans.get(i);
            boolean done = p.stageNo() < expected;
            if (p.stageNo()!=i+1 || p.amount().signum()<=0 || p.dueAt()==null
                    || !(done ? "EXECUTED" : "PENDING").equals(p.status()))
                throw new GlobalException(409,"结算期次已变化，请刷新后重试");
            if (done) released=released.add(p.amount()); else pending=pending.add(p.amount());
        }
        if (released.compareTo(o.getSettledAmount())!=0 || pending.compareTo(o.getHeldAmount())!=0
                || released.add(pending).compareTo(o.getAmount())!=0)
            throw new GlobalException(409,"计划与订单金额不一致");
        Plan next=plans.get(expected-1);
        if (!simulate && next.dueAt().isAfter(now)) throw new GlobalException(409,"当前期次尚未到期");
        return next;
    }

    private void changeInventory(GoodsOrder o, GoodsStatus to) {
        if (goods.updateStatusCas(o.getGoodsId(),to.getValue(),GoodsStatus.TRADE_LOCKED.getValue())!=1)
            throw new GlobalException(409,"商品锁已变化，请核查订单");
    }
}
