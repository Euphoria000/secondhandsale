package com.campus.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class RegisterDTO {
    @NotBlank(message = "账号不能为空")
    @Pattern(regexp = "^[0-9a-zA-Z]{6,20}$", message = "账号须为 6 至 20 位字母或数字")
    @Schema(description = "登录账号（历史字段名，非手机号登录）")
    private String studentNo;

    @NotBlank(message = "昵称不能为空")
    @Size(min = 1, max = 30, message = "昵称长度需在1-30之间")
    @Schema(description = "昵称")
    private String nickname;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在6-32位之间")
    @Schema(description = "登录密码，6 至 32 位", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String password;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    @Schema(description = "手机号")
    private String phone;
}
