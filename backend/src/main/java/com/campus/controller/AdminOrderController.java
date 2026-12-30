package com.campus.controller;

import com.campus.common.Result;
import com.campus.pojo.GoodsOrder;
import com.campus.pojo.PageResult;
import com.campus.service.GoodsOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "管理端 · 订单")
@RestController
@RequestMapping("/api/admin/order")
@RequiredArgsConstructor
public class AdminOrderController {
    private final GoodsOrderService goodsOrderService;

    @Operation(summary = "分页查询订单",
            description = "按订单号、下单快照标题、双方昵称或账号检索。状态 5 交易中、2 已完成、3 已取消或退款。")
    @GetMapping("/list")
    public Result<PageResult<GoodsOrder>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return Result.success(goodsOrderService.getAdminOrderList(pageNum, pageSize, keyword, status));
    }

    @Operation(summary = "查询订单详情",
            description = "返回订单基础信息及快照标题和图片；完整快照、资金流水和结算计划见 GET /api/order/{id}/trade。")
    @GetMapping("/detail/{id}")
    public Result<GoodsOrder> detail(@PathVariable Long id) {
        return Result.success(goodsOrderService.getAdminOrderDetail(id));
    }
}
