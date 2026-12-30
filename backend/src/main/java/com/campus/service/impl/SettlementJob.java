package com.campus.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 扫描只挑候选。实际操作在 TradeService 逐笔独立事务内加锁复核。 */
@Component
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class SettlementJob {
    private final JdbcTemplate db;
    private final TradeService trades;
    private record Due(long orderId, int stageNo) {}

    @Scheduled(initialDelay=10000, fixedDelay=30000)
    public void expireUnpaid() {
        var ids=db.queryForList("""
                SELECT order_id FROM goods_order
                 WHERE trade_stage='WAIT_PAYMENT' AND status=5 AND pay_deadline<=CURRENT_TIMESTAMP
                 ORDER BY pay_deadline,order_id LIMIT 100
                """, Long.class);
        for (long id:ids) {
            try {
                trades.expireUnpaid(id);
            } catch (RuntimeException ex) {
                log.error("未付款订单 {} 超时关闭失败，下次扫描重试",id,ex);
            }
        }
    }

    @Scheduled(initialDelay=10000, fixedDelay=30000)
    public void releaseDue() {
        var due=db.query("""
                SELECT p.order_id,p.stage_no FROM settlement_plan p JOIN goods_order o ON p.order_id=o.order_id
                 WHERE p.status='PENDING' AND p.due_at<=CURRENT_TIMESTAMP AND o.status=5 AND o.trade_stage='RETENTION'
                   AND NOT EXISTS (SELECT 1 FROM settlement_plan prev WHERE prev.order_id=p.order_id
                                   AND prev.stage_no<p.stage_no AND prev.status<>'EXECUTED')
                   AND NOT EXISTS (SELECT 1 FROM after_sale_case c WHERE c.order_id=p.order_id AND c.decision='PENDING')
                 ORDER BY p.due_at,p.order_id LIMIT 100
                """, (rs,n) -> new Due(rs.getLong("order_id"),rs.getInt("stage_no")));
        for (Due stage:due) {
            try {
                trades.settleDue(stage.orderId(),stage.stageNo());
            } catch (RuntimeException ex) {
                log.error("订单 {} 第 {} 期自动结算失败，下次扫描重试",stage.orderId(),stage.stageNo(),ex);
            }
        }
    }
}
