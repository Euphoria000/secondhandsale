package com.campus;

import com.campus.mapper.GoodsOrderMapper;
import com.campus.service.impl.SettlementJob;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CampusTradingApplicationTests {
    // 上下文测试不得对演示库中的到期订单执行结算。
    @MockBean SettlementJob job;
    @Autowired SqlSessionFactory sessions;

    @Test
    void contextLoads() {
        assertNotNull(sessions);
    }

    private String sql(String method, Map<String, Object> parameters) {
        return sessions.getConfiguration().getMappedStatement(GoodsOrderMapper.class.getName()+"."+method)
                .getBoundSql(parameters).getSql().replaceAll("\\s+", " ").trim();
    }

    @Test
    void purchaseStatsAndSnapshotQueriesStayIndependentFromInspectionReview() {
        for (String metric : List.of("countPurchaseTotal", "countTodayNew", "countCompletedTotal",
                "countCompletedToday", "sumGmvTotal", "sumGmvToday", "selectOrderTrend",
                "sumRetainedAmount")) {
            assertTrue(sql(metric,Map.of()).contains("WHERE trade_type = 0"),metric);
        }
        assertTrue(sql("countPendingInspections",Map.of()).contains("FROM goods_inspection WHERE status = 'PENDING'"));
        assertTrue(sql("lockGoods",Map.of()).contains("FOR UPDATE"));
        assertTrue(sql("lockOrder",Map.of()).contains("FOR UPDATE"));
        String retained = sql("sumRetainedAmount",Map.of());
        assertTrue(retained.contains("SUM(held_amount)") && retained.contains("trade_stage = 'RETENTION'"));
        for (String query : List.of("selectAdminList", "countAdminList", "selectById", "selectByUserId")) {
            String statement = sql(query,Map.of("keyword","手机", "status",2, "type","buy"));
            assertTrue(statement.contains("JOIN order_snapshot snap ON snap.order_id = o.order_id"),query);
            assertFalse(statement.contains("goods_inspection"),query);
            assertFalse(statement.contains("g.title"),query);
            if (!"countAdminList".equals(query)) {
                assertTrue(statement.contains("snap.title AS goodsTitle"),query);
                assertTrue(statement.contains("snap.images AS goodsImage"),query);
            }
        }
    }
}
