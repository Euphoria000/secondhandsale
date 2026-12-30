package com.campus.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.campus.common.Result;
import com.campus.pojo.TradeAction;
import com.campus.pojo.TradeDetail;
import com.campus.service.impl.TradeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name="履约与三期结算")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/order/{id}/trade")
public class TradeController {
    private final TradeService trades;

    @Operation(summary="查询订单快照、结算计划和可执行动作",
            description="交易双方或管理员可查。snapshot.inspection 仅为下单时的公开摘要，不做交易判断。未付款无计划，付款产生 WAITING 三期，验收时设置 dueAt。金额单位元，时间为本地时间。")
    @GetMapping
    public Result<TradeDetail> detail(@PathVariable long id) {
        return Result.success(trades.detail(id, StpUtil.getLoginIdAsLong(), StpUtil.hasRole("admin")));
    }

    @Operation(summary="付款、发货、签收、验收、取消或逐期模拟到期",
            description="买家 PAY 后全额冻结；卖家 SHIP 必填 trackingNo；买家 SIGN 后再 ACCEPT，按验收时、48 小时、168 小时分别放款 60%、30%、10%，末期补分币差。发货前双方可 CANCEL。未付款达 30 分钟即取消。仅演示管理员可 DEMO_DUE，必填 expectedStageNo 为下一待执行期号 2 或 3。存在待处理售后时不放款。成功后重查，动作冲突返回业务码 409。")
    @PostMapping
    public Result<Void> apply(@PathVariable long id, @Valid @RequestBody TradeAction action) {
        boolean accepted=trades.apply(id,StpUtil.getLoginIdAsLong(),StpUtil.hasRole("admin"),action);
        return accepted ? Result.success() : Result.error(409,"付款已超时，已关闭订单并恢复商品在售");
    }
}
