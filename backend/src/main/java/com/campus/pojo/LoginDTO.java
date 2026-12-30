package com.campus.pojo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class LoginDTO {
    @NotBlank(message = "账号不能为空")
    @Schema(description = "登录账号（历史字段名，非手机号登录）")
    private String studentNo;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度必须在6-32位之间")
    @Schema(description = "登录密码，6 至 32 位", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String password;
}
