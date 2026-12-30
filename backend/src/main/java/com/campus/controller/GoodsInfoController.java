package com.campus.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.campus.common.Result;
import com.campus.pojo.GoodsInfo;
import com.campus.pojo.GoodsQueryDTO;
import com.campus.pojo.PageResult;
import com.campus.service.GoodsInfoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "商品")
@RestController
@RequestMapping("/api/goods")
public class GoodsInfoController {

    @Autowired
    private GoodsInfoService goodsInfoService;

    @Operation(summary = "发布商品",
            description = "按当前账号发布在售商品。图片传 JSON 数组字符串，最低售价 0.10 元。质检凭证为可选增信信息，发布后单独上传。")
    @PostMapping("/publish")
    public Result<Void> publish(@Valid @RequestBody GoodsInfo goodsInfo) {
        StpUtil.checkLogin();
        long userId = StpUtil.getLoginIdAsLong();
        goodsInfoService.publish(goodsInfo, userId);
        return Result.success();
    }

    @Operation(summary = "更新商品",
            description = "仅发布者，必须传 goodsId、分类、标题和价格；交易锁定期间返回业务码 409。")
    @PostMapping("/update")
    public Result<Void> update(@Valid @RequestBody GoodsInfo goodsInfo) {
        StpUtil.checkLogin();
        long userId = StpUtil.getLoginIdAsLong();
        goodsInfoService.updateGoods(goodsInfo, userId);
        return Result.success();
    }

    @Operation(summary = "商品列表",
            description = "查询商品标题或描述，默认只查在售；空条件请发送 {}。每件商品带 inspection 公开摘要，服务端批量取数。质检状态不影响购买。")
    @PostMapping("/list")
    public Result<PageResult<GoodsInfo>> getList(@RequestBody GoodsQueryDTO query) {
        return Result.success(goodsInfoService.getList(query));
    }

    @Operation(summary = "查询我发布的商品",
            description = "当前发布者的商品，含非在售状态，最多 100 条。")
    @GetMapping("/myPublished")
    public Result<List<GoodsInfo>> getMyPublished() {
        StpUtil.checkLogin();
        long userId = StpUtil.getLoginIdAsLong();
        GoodsQueryDTO queryDTO = new GoodsQueryDTO();
        queryDTO.setUserId(userId);
        queryDTO.setStatus(-1); // 查询所有状态的发布商品
        queryDTO.setPageSize(100); // 获取全部
        PageResult<GoodsInfo> pageResult = goodsInfoService.getList(queryDTO);
        return Result.success(pageResult.getList());
    }

    @Operation(summary = "商品详情",
            description = "按商品主键查询。商品不存在时 data 可能为 null；浏览量按 IP 和商品短期去重。")
    @GetMapping("/detail/{id}")
    public Result<GoodsInfo> getDetail(@PathVariable Long id,
                                       jakarta.servlet.http.HttpServletRequest request) {
        String clientIp = request.getRemoteAddr();
        GoodsInfo goodsInfo = goodsInfoService.getDetail(id, clientIp);
        return Result.success(goodsInfo);
    }

    @Operation(summary = "更新商品状态（上架/下架）",
            description = "仅发布者可操作。status=0 上架、2 下架；已售或锁定商品不可变更。")
    @PostMapping("/updateStatus")
    public Result<Void> updateStatus(@RequestParam Long goodsId, @RequestParam Integer status) {
        StpUtil.checkLogin();
        goodsInfoService.updateStatus(goodsId, status, StpUtil.getLoginIdAsLong());
        return Result.success();
    }
}
