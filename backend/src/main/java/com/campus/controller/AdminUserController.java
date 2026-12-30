package com.campus.controller;

import com.campus.common.Result;
import com.campus.pojo.PageResult;
import com.campus.pojo.SysUser;
import com.campus.service.SysUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@Tag(name = "管理端 · 用户")
@RestController
@RequestMapping("/api/admin/user")
public class AdminUserController {

    @Autowired
    private SysUserService sysUserService;

    @Operation(summary = "用户列表",
            description = "按账号、昵称或电话及启用状态分页筛选，返回资料不含密码。")
    @GetMapping("/list")
    public Result<PageResult<SysUser>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return Result.success(sysUserService.getAdminUserList(pageNum, pageSize, keyword, status));
    }

    @Operation(summary = "用户启用/禁用",
            description = "仅修改普通用户状态，管理员状态不可修改。")
    @PostMapping("/updateStatus")
    public Result<Void> updateStatus(@RequestParam Long userId, @RequestParam Integer status) {
        sysUserService.updateUserStatus(userId, status);
        return Result.success();
    }
}
