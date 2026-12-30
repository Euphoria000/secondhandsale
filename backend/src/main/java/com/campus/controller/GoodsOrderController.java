package com.campus.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.campus.common.Result;
import com.campus.pojo.CreateOrderDTO;
import com.campus.pojo.GoodsOrder;
import com.campus.service.GoodsOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "交易订单")
@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class GoodsOrderController {
    private final GoodsOrderService goodsOrderService;

    @Operation(summary = "创建待付款订单并锁定商品",
            description = "显式传 JSON 整数 tradeType=0 和正整数 goodsId。按服务端售价保存商品及公开质检快照，禁止自购，最低 0.10 元。下单不扣款；30 分钟内由买家提交 PAY。库存冲突返回业务码 409，超时请先查买入列表。")
    @PostMapping("/create")
    public Result<GoodsOrder> createOrder(@RequestBody CreateOrderDTO dto) {
        return Result.success(goodsOrderService.createOrder(dto, StpUtil.getLoginIdAsLong()));
    }

    @Operation(summary = "查询我的买入订单",
            description = "按创建时间倒序。列表使用下单时的标题、价格与图片；使用 orderId 查询交易详情。")
    @GetMapping("/myBuy")
    public Result<List<GoodsOrder>> getMyBuyOrders() {
        return Result.success(goodsOrderService.getMyBuyOrders(StpUtil.getLoginIdAsLong()));
    }

    @Operation(summary = "查询我的卖出订单",
            description = "按创建时间倒序。卖家在 WAIT_SHIP 阶段登记物流单号发货；以 GET /api/order/{id}/trade 的 actions 为准。")
    @GetMapping("/mySell")
    public Result<List<GoodsOrder>> getMySellOrders() {
        return Result.success(goodsOrderService.getMySellOrders(StpUtil.getLoginIdAsLong()));
    }
}
