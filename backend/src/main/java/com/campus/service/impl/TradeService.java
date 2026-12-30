package com.campus.service.impl;

import com.campus.exception.GlobalException;
import com.campus.mapper.GoodsOrderMapper;
import com.campus.pojo.GoodsOrder;
import com.campus.pojo.Notification;
import com.campus.pojo.OrderStatus;
import com.campus.pojo.TradeAction;
import com.campus.pojo.TradeDetail;
import com.campus.service.NotificationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 管理单件商品履约，权限与阶段校验独立于任何质检信息。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TradeService {
    private final GoodsOrderMapper orders;
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final SettlementService settlements;
    private final TradeJournal journal;
    private final NotificationService notifications;
    @Value("${trade.demo:false}") private boolean demo;

    static String role(GoodsOrder order, long user, boolean admin) {
        if (order == null) throw new GlobalException(404,"未找到交易订单");
        // 管理员不能以后台身份对自己的买入/卖出订单模拟结算。
        if (order.getBuyerId()==user) return "BUYER";
        if (order.getSellerId()==user) return "SELLER";
        if (admin) return "ADMIN";
        throw new GlobalException(403,"仅交易双方和管理员可查看本单");
    }

    static List<String> actions(String stage, String actor, boolean demo, boolean blocked, boolean expired) {
        if (expired) return List.of();
        return switch (stage+":"+actor) {
            case "WAIT_PAYMENT:BUYER" -> List.of("PAY","CANCEL");
            case "WAIT_PAYMENT:SELLER" -> List.of("CANCEL");
            case "WAIT_SHIP:SELLER" -> List.of("SHIP","CANCEL");
            case "WAIT_SHIP:BUYER" -> List.of("CANCEL");
            case "SHIPPED:BUYER" -> List.of("SIGN");
            case "SIGNED:BUYER" -> blocked ? List.of() : List.of("ACCEPT");
            case "RETENTION:ADMIN" -> demo && !blocked ? List.of("DEMO_DUE") : List.of();
            default -> List.of();
        };
    }

    static boolean expired(GoodsOrder order, LocalDateTime now) {
        return "WAIT_PAYMENT".equals(order.getTradeStage()) && !order.getPayDeadline().isAfter(now);
    }

    private boolean blocked(GoodsOrder order) {
        return ("RETENTION".equals(order.getTradeStage()) || "SIGNED".equals(order.getTradeStage()))
                && settlements.blocked(order.getOrderId());
    }

    private Map<String,Object> readInspection(String source) {
        try {
            return json.readValue(source,new TypeReference<Map<String,Object>>() {});
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("下单时的商品摘要格式异常",ex);
        }
    }

    @Transactional(readOnly=true)
    public TradeDetail detail(long id, long user, boolean admin) {
        GoodsOrder o=orders.selectById(id);
        String actor=role(o,user,admin);
        var snapshot = db.queryForObject("""
                SELECT title, price, description, images, inspection FROM order_snapshot WHERE order_id=?
                """, (rs,n) -> new TradeDetail.Snapshot(rs.getString("title"), rs.getBigDecimal("price"),
                rs.getString("description"),rs.getString("images"),readInspection(rs.getString("inspection"))),id);
        List<String> allowed = actions(o.getTradeStage(),actor,demo,blocked(o),expired(o,orders.now()));
        return new TradeDetail(o,snapshot,settlements.plans(id),allowed,
                db.queryForList("SELECT record_no,record_type,amount,receiver_type,remark,created_time FROM settlement_record WHERE order_id=? ORDER BY id",id),
                db.queryForList("SELECT event_type,actor_role,detail,created_time FROM order_event WHERE order_id=? ORDER BY id",id));
    }

    /** 若付款截止时间恰好已过，先提交关闭和解锁，控制器在事务外返回 409。 */
    @Transactional(rollbackFor=Exception.class)
    public boolean apply(long id, long user, boolean admin, TradeAction cmd) {
        GoodsOrder o=orders.lockOrder(id);
        String actor=role(o,user,admin);
        String before=o.getTradeStage();
        // 使用取得行锁后的数据库时间，避免排队时跨过支付截止时刻。
        LocalDateTime now=orders.now();
        if (cmd==null || cmd.action()==null || !actions(before,actor,demo,blocked(o),false).contains(cmd.action()))
            throw new GlobalException(409,"当前角色或阶段不支持此操作，请刷新订单");
        if (expired(o,now)) {
            timeout(o);
            return false;
        }
        String note=switch (cmd.action()) {
            case "PAY" -> {
                settlements.pay(o,now);
                yield "买家已模拟付款，全额冻结，已生成三期结算计划";
            }
            case "SHIP" -> {
                o.setTrackingNo(trackingNo(cmd.trackingNo()));
                o.setTradeStage("SHIPPED");
                yield "卖家已发货，物流单号："+o.getTrackingNo();
            }
            case "SIGN" -> {
                o.setTradeStage("SIGNED");
                yield "买家已签收，等待验收，货款仍全额冻结";
            }
            case "ACCEPT" -> {
                settlements.accept(o,now);
                yield "买家已验收，第 1 期已结算，其余两期按验收时间计算";
            }
            case "CANCEL" -> {
                settlements.cancel(o);
                yield "WAIT_PAYMENT".equals(before) ? "未付款取消，商品恢复在售" : "发货前取消，已全额退款并撤销三期计划";
            }
            case "DEMO_DUE" -> {
                Integer expected=cmd.expectedStageNo();
                if (expected==null || expected<2 || expected>3)
                    throw new GlobalException(400,"演示时必须提交待执行期号 expectedStageNo（2 或 3）");
                settlements.releaseNext(o,expected,now,true);
                yield "管理员模拟第 "+expected+" 期到期，本期已结算";
            }
            default -> throw new GlobalException(400,"未知交易动作");
        };
        journal.save(o,before,user,actor,cmd.action(),note);
        if ("PAY".equals(cmd.action())) notifySellerAfterCommit(o);
        return true;
    }

    static String trackingNo(String raw) {
        String number=raw==null ? "" : raw.strip();
        if (number.isEmpty() || number.length()>64 || number.codePoints().anyMatch(c ->
                Character.isISOControl(c) || Character.isWhitespace(c) || Character.isSpaceChar(c)))
            throw new GlobalException(400,"请输入有效物流单号（1 至 64 个字符，不含空白）");
        return number;
    }

    private void notifySellerAfterCommit(GoodsOrder o) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                try {
                    notifications.sendToUser(o.getSellerId(),new Notification("ORDER_CREATED","验享购 · 新订单",
                            "订单 "+o.getOrderNo()+" 已付款，请安排发货",o.getOrderId()));
                } catch (RuntimeException err) {
                    log.warn("订单 {} 已付款，通知卖家失败",o.getOrderId(),err);
                }
            }
        });
    }

    private void timeout(GoodsOrder o) {
        settlements.cancel(o);
        journal.save(o,"WAIT_PAYMENT",null,"SYSTEM","TIMEOUT","超过 30 分钟未付款，订单已取消，商品恢复在售");
    }

    @Transactional(rollbackFor=Exception.class)
    public void expireUnpaid(long id) {
        GoodsOrder o=orders.lockOrder(id);
        if (o!=null && expired(o,orders.now())) timeout(o);
    }

    /** 扫描和实际执行之间可能已由管理员或另一实例完成，锁内先重新验证候选期号。 */
    @Transactional(rollbackFor=Exception.class)
    public void settleDue(long id, int expected) {
        GoodsOrder o=orders.lockOrder(id);
        if (o==null || !"RETENTION".equals(o.getTradeStage()) || o.getStatus()!=OrderStatus.IN_PROGRESS.getValue()) return;
        LocalDateTime now=orders.now();
        var next=settlements.plans(id).stream().filter(p -> "PENDING".equals(p.status())).findFirst().orElse(null);
        if (next==null || next.stageNo()!=expected || next.dueAt()==null || next.dueAt().isAfter(now) || settlements.blocked(id)) return;
        settlements.releaseNext(o,expected,now,false);
        journal.save(o,"RETENTION",null,"SYSTEM","DUE","第 "+expected+" 期已到期，系统自动结算");
    }
}
