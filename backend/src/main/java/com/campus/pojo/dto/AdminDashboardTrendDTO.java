package com.campus.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminDashboardTrendDTO {
    @Schema(description = "统计日期 yyyy-MM-dd")
    private String date;
    @Schema(description = "当日购买订单数")
    private long orderCount;
    @Schema(description = "当日创建且已完成的购买金额（元）")
    private BigDecimal gmv;
    @Schema(description = "当日新增用户")
    private long newUsers;
    @Schema(description = "当日新增商品")
    private long newGoods;
}

