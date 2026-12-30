package com.campus.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class UpdatePasswordDTO {
    @NotBlank(message = "原密码不能为空")
    @Schema(description = "原密码", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String oldPassword;

    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 32, message = "新密码长度必须在6-32位之间")
    @Schema(description = "新密码，6 至 32 位", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String newPassword;
}
