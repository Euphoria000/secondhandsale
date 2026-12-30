package com.campus.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.campus.common.Result;
import com.campus.pojo.LoginDTO;
import com.campus.pojo.SysUser;
import com.campus.pojo.dto.RegisterDTO;
import com.campus.service.SysUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@Tag(name = "账号与会话")
@RestController
@RequestMapping("/api/user")
public class SysUserController {

    @Autowired
    private SysUserService sysUserService;

    @Operation(summary = "用户登录",
            description = "买家、卖家和管理员共用。studentNo 为登录账号；成功返回 data.token，后续请求头 Authorization 原样携带该值，无 Bearer 前缀。")
    @PostMapping("/login")
    public Result<Map<String, String>> login(@Valid @RequestBody LoginDTO loginDTO) {
        String token = sysUserService.login(loginDTO);
        Map<String, String> map = new HashMap<>();
        map.put("token", token);
        return Result.success(map);
    }

    @Operation(summary = "用户注册",
            description = "创建普通账号，账号为 6 至 20 个字母或数字；昵称 1 至 30 字，密码 6 至 32 位。注册成功后另行登录。")
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterDTO dto) {
        SysUser sysUser = new SysUser();
        sysUser.setStudentNo(dto.getStudentNo());
        sysUser.setNickname(dto.getNickname());
        sysUser.setPassword(dto.getPassword());
        sysUser.setPhone(dto.getPhone());
        sysUserService.register(sysUser);
        return Result.success();
    }

    @Operation(summary = "获取用户信息",
            description = "返回当前账号资料和角色；role=1 表示管理员，不返回密码。")
    @GetMapping("/info")
    public Result<SysUser> getUserInfo() {
        StpUtil.checkLogin();
        long userId = StpUtil.getLoginIdAsLong();
        SysUser userInfo = sysUserService.getUserInfo(userId);
        return Result.success(userInfo);
    }

    @Operation(summary = "更新用户信息",
            description = "至少提交一项非空昵称、手机号或头像地址；未提交字段保持原值。")
    @PostMapping("/update")
    public Result<Void> updateUser(@RequestBody com.campus.pojo.dto.UpdateUserDTO dto) {
        StpUtil.checkLogin();
        long userId = StpUtil.getLoginIdAsLong();
        sysUserService.updateUser(userId, dto);
        return Result.success();
    }

    @Operation(summary = "修改密码",
            description = "校验原密码后修改当前账号密码，新密码 6 至 32 位。")
    @PostMapping("/updatePassword")
    public Result<Void> updatePassword(@Valid @RequestBody com.campus.pojo.dto.UpdatePasswordDTO dto) {
        StpUtil.checkLogin();
        long userId = StpUtil.getLoginIdAsLong();
        sysUserService.updatePassword(userId, dto.getOldPassword(), dto.getNewPassword());
        return Result.success();
    }

    @Operation(summary = "退出登录",
            description = "结束当前会话，未登录时也返回成功。")
    @PostMapping("/logout")
    public Result<Void> logout() {
        if (StpUtil.isLogin()) {
            StpUtil.logout();
        }
        return Result.success();
    }
}
