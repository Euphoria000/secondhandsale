package com.campus.pojo;

import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class GoodsComment {
    @Schema(description = "留言主键", accessMode = Schema.AccessMode.READ_ONLY)
    private Long commentId;
    @NotNull(message = "商品ID不能为空")
    @Schema(description = "商品主键；编辑时必填")
    private Long goodsId;
    @Schema(description = "用户主键", accessMode = Schema.AccessMode.READ_ONLY)
    private Long userId;
    @NotBlank(message = "留言内容不能为空")
    @Size(max = 1000, message = "留言内容最长1000个字符")
    @Schema(description = "留言正文")
    private String content;
    @Schema(description = "回复的父留言编号，根留言可省略")
    private Long parentId;
    @Schema(description = "创建时间", accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createTime;

    @Schema(description = "昵称", accessMode = Schema.AccessMode.READ_ONLY)
    private String nickname;
    @Schema(description = "头像路径", accessMode = Schema.AccessMode.READ_ONLY)
    private String avatar;
    @Schema(description = "父留言作者昵称", accessMode = Schema.AccessMode.READ_ONLY)
    private String parentNickname;
}