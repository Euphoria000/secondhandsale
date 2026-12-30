package com.campus.pojo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Schema(name = "Detail", description = "交易详情：下单快照、三期计划、可用动作、流水与事件")
public record TradeDetail(
        GoodsOrder order,
        Snapshot snapshot,
        @Schema(description="付款后生成，按期号升序；未付款为空数组") List<Plan> plans,
        @Schema(description="按当前登录人和阶段计算；仅演示环境管理员可模拟到期") List<String> actions,
        @Schema(description="模拟资金流水，按写入顺序，内部字段为下划线命名") List<Map<String,Object>> ledger,
        @Schema(description="订单事件，按写入顺序，内部字段为下划线命名") List<Map<String,Object>> events) {

    public record Snapshot(
            @Schema(description="下单时标题") String title,
            @Schema(description="下单时售价（元）") BigDecimal price,
            @Schema(description="下单时卖家描述") String description,
            @Schema(description="图片路径 JSON 数组字符串，与商品接口一致") String images,
            @Schema(description="下单时公开质检摘要，不根据当前审核结果或时间重算") Map<String,Object> inspection) {}

    public record Plan(
            @Schema(description="期号，从 1 开始") int stageNo,
            @Schema(description="整数百分比，依次 60、30、10") int ratio,
            @Schema(description="本期金额（元）；末期补足分币尾差") BigDecimal amount,
            @Schema(description="相对买家验收时刻的小时数，依次 0、48、168") int delayHours,
            @Schema(description="计划执行时间，验收后确定") LocalDateTime dueAt,
            @Schema(allowableValues={"WAITING","PENDING","EXECUTED","CANCELLED"},description="等待验收、待执行、已结算、已取消") String status,
            @Schema(description="实际执行时间，仅已结算时有值") LocalDateTime executedAt) {}
}
