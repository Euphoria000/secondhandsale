package com.campus.pojo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class SysUser {
    @Schema(description = "用户主键")
    private Long userId;
    @Schema(description = "登录账号（历史字段名，非手机号登录）")
    private String studentNo;
    @Schema(description = "昵称")
    private String nickname;
    @JsonIgnore
    private String password;
    @Schema(description = "手机号")
    private String phone;
    @Schema(description = "头像路径")
    private String avatar;
    @Schema(description = "0 禁用，1 启用")
    private Integer status;
    @Schema(description = "0 普通用户，1 管理员")
    private Integer role; // 0-普通用户, 1-管理员
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}