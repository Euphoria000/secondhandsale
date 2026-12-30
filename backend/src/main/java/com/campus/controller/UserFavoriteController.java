package com.campus.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.campus.common.Result;
import com.campus.pojo.GoodsInfo;
import com.campus.service.UserFavoriteService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "收藏")
@RestController
@RequestMapping("/api/favorite")
public class UserFavoriteController {

    @Autowired
    private UserFavoriteService userFavoriteService;

    @Operation(summary = "收藏商品",
            description = "收藏指定商品，已有收藏不重复新增。")
    @PostMapping("/add")
    public Result<Void> addFavorite(@RequestParam Long goodsId) {
        StpUtil.checkLogin();
        userFavoriteService.addFavorite(StpUtil.getLoginIdAsLong(), goodsId);
        return Result.success();
    }

    @Operation(summary = "取消收藏",
            description = "移除当前账号对该商品的收藏。")
    @PostMapping("/remove")
    public Result<Void> removeFavorite(@RequestParam Long goodsId) {
        StpUtil.checkLogin();
        userFavoriteService.removeFavorite(StpUtil.getLoginIdAsLong(), goodsId);
        return Result.success();
    }

    @Operation(summary = "检查是否收藏",
            description = "未登录时返回 false；已登录时返回本人收藏状态。")
    @GetMapping("/check")
    public Result<Boolean> checkFavorite(@RequestParam Long goodsId) {
        if (!StpUtil.isLogin()) {
            return Result.success(false);
        }
        boolean isFavorite = userFavoriteService.checkFavorite(StpUtil.getLoginIdAsLong(), goodsId);
        return Result.success(isFavorite);
    }

    @Operation(summary = "收藏列表",
            description = "返回当前用户收藏的商品列表。")
    @GetMapping("/list")
    public Result<List<GoodsInfo>> getFavoriteList() {
        StpUtil.checkLogin();
        List<GoodsInfo> list = userFavoriteService.getFavoriteList(StpUtil.getLoginIdAsLong());
        return Result.success(list);
    }
}
