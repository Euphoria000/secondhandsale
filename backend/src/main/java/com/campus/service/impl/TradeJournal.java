package com.campus.service.impl;

import com.campus.exception.GlobalException;
import com.campus.mapper.GoodsOrderMapper;
import com.campus.pojo.GoodsOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** 账本和事件始终参与订单事务，禁止单独记账。 */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class TradeJournal {
    private final JdbcTemplate db;
    private final GoodsOrderMapper orders;

    public void created(GoodsOrder order) {
        event(order, null, order.getBuyerId(), "BUYER", "CREATE", "已创建订单并预留商品，等待付款");
    }

    public void save(GoodsOrder order, String before, Long actorId, String role, String type, String note) {
        // 未付款（含超时、主动取消）实付为零。付款后用不可变的支付记录作为资金守恒基准。
        BigDecimal paid = db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM payment_record WHERE order_id=?",
                BigDecimal.class, order.getOrderId());
        checkBalance(order, paid);
        if (orders.updateTrade(order, before) != 1) throw new GlobalException(409,"订单已变更，请刷新");
        event(order, before, actorId, role, type, note);
    }

    static void checkBalance(GoodsOrder order, BigDecimal paid) {
        boolean unpaid = "WAIT_PAYMENT".equals(order.getTradeStage()) || "CANCELLED".equals(order.getTradeStage());
        BigDecimal held = order.getHeldAmount();
        BigDecimal settled = order.getSettledAmount();
        BigDecimal refunded = order.getRefundedAmount();
        if (paid == null || paid.compareTo(unpaid ? BigDecimal.ZERO : order.getAmount()) != 0
                || held.signum() < 0 || settled.signum() < 0 || refunded.signum() < 0
                || paid.compareTo(held.add(settled).add(refunded)) != 0) {
            throw new GlobalException(409, "订单实付、冻结、结算及退款金额不一致");
        }
    }

    private void event(GoodsOrder order, String before, Long actorId, String role, String type, String note) {
        db.update("""
                INSERT INTO order_event(order_id, actor_id, actor_role, event_type, from_stage, to_stage, detail)
                VALUES(?,?,?,?,?,?,?)
                """, order.getOrderId(), actorId, role, type, before, order.getTradeStage(), note);
    }

    public void post(GoodsOrder order, String key, String type, BigDecimal amount, String receiver,
                     Long receiverId, String note) {
        if (amount.signum() <= 0) throw new GlobalException(409, "金额必须大于零");
        // 订单和固定业务键（HOLD / STAGE-1..3 / REFUND）构成独立于请求次数的唯一流水号。
        db.update("""
                INSERT INTO settlement_record(order_id,record_no,record_type,amount,receiver_type,receiver_id,remark)
                VALUES(?,?,?,?,?,?,?)
                """, order.getOrderId(), "TR-" + order.getOrderId() + "-" + key, type, amount, receiver, receiverId, note);
    }
}
