package com.campus.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.campus.common.Result;
import com.campus.pojo.GoodsComment;
import com.campus.service.GoodsCommentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "商品留言")
@RestController
@RequestMapping("/api/comment")
public class GoodsCommentController {

    @Autowired
    private GoodsCommentService goodsCommentService;

    @Operation(summary = "发表留言",
            description = "以当前账号发布留言；回复已有留言时附 parentId。")
    @PostMapping("/add")
    public Result<Void> addComment(@Valid @RequestBody GoodsComment comment) {
        StpUtil.checkLogin();
        long userId = StpUtil.getLoginIdAsLong();
        goodsCommentService.addComment(comment, userId);
        return Result.success();
    }

    @Operation(summary = "留言列表",
            description = "按商品编号返回留言与回复，parentId 指向父留言。")
    @GetMapping("/list/{goodsId}")
    public Result<List<GoodsComment>> getComments(@PathVariable Long goodsId) {
        return Result.success(goodsCommentService.getCommentsByGoodsId(goodsId));
    }
}
