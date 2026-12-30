package com.campus.controller;

import com.campus.common.Result;
import com.campus.pojo.GoodsCategory;
import com.campus.service.GoodsCategoryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "管理端 · 分类")
@RestController
@RequestMapping("/api/admin/category")
public class AdminCategoryController {

    @Autowired
    private GoodsCategoryService goodsCategoryService;

    @Operation(summary = "分类列表",
            description = "按名称及启用状态筛选分类，不分页。")
    @GetMapping("/list")
    public Result<List<GoodsCategory>> list(@RequestParam(required = false) String keyword, @RequestParam(required = false) Integer status) {
        return Result.success(goodsCategoryService.getAdminList(keyword, status));
    }

    @Operation(summary = "新增分类",
            description = "名称必填；parentId、sort 默认 0，status 默认 1。")
    @PostMapping("/create")
    public Result<GoodsCategory> create(@RequestBody GoodsCategory category) {
        return Result.success(goodsCategoryService.create(category));
    }

    @Operation(summary = "编辑分类",
            description = "categoryId 与名称必填；请同时传入原排序、父级和状态，否则分别重置为 0、0 和 1。")
    @PostMapping("/update")
    public Result<Void> update(@RequestBody GoodsCategory category) {
        goodsCategoryService.update(category);
        return Result.success();
    }

    @Operation(summary = "分类启用/禁用",
            description = "status=1 启用，0 禁用；刷新分类缓存。")
    @PostMapping("/updateStatus")
    public Result<Void> updateStatus(@RequestParam Long categoryId, @RequestParam Integer status) {
        goodsCategoryService.updateStatus(categoryId, status);
        return Result.success();
    }

    @Operation(summary = "停用分类（软删除）",
            description = "等同于禁用，保留历史关联，可重新启用。")
    @PostMapping("/delete")
    public Result<Void> delete(@RequestParam Long categoryId) {
        goodsCategoryService.delete(categoryId);
        return Result.success();
    }
}
