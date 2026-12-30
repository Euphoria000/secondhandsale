package com.campus.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class AdminDashboardStatsDTO {
    @Schema(description = "用户数")
    private long userTotal;
    @Schema(description = "今日新增用户")
    private long userToday;
    @Schema(description = "商品总数")
    private long goodsTotal;
    @Schema(description = "在售商品数")
    private long goodsOnSale;
    @Schema(description = "今日新增商品")
    private long goodsToday;
    @Schema(description = "购买订单数")
    private long orderTotal;
    @Schema(description = "今日创建的购买订单数")
    private long orderToday;
    @Schema(description = "已完成购买订单数")
    private long orderCompletedTotal;
    @Schema(description = "今日创建且已完成的购买订单数")
    private long orderCompletedToday;
    @Schema(description = "已完成购买订单金额合计（元）")
    private java.math.BigDecimal gmvTotal;
    @Schema(description = "今日创建且已完成的购买金额（元）")
    private java.math.BigDecimal gmvToday;
    @Schema(description = "状态为 PENDING 的待审核商品凭证数")
    private long pendingInspections;
    @Schema(description = "保留期内尾款合计（元）")
    private java.math.BigDecimal retainedAmount;
}
