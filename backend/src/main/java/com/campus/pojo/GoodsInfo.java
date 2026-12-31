package com.campus.pojo;

import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import com.fasterxml.jackson.annotation.JsonProperty;

@Data
public class GoodsInfo {
    @Schema(description = "商品主键；编辑时必填")
    private Long goodsId;
    @Schema(description = "用户主键", accessMode = Schema.AccessMode.READ_ONLY)
    private Long userId;
    @NotNull(message = "分类不能为空")
    @Schema(description = "分类主键；创建分类时由系统分配")
    private Long categoryId;
    @NotBlank(message = "商品标题不能为空")
    @Size(max = 100, message = "商品标题最长100个字符")
    @Schema(description = "商品标题")
    private String title;
    @NotBlank(message = "请填写商品描述")
    @Size(max = 2000, message = "商品描述最长2000个字符")
    @Schema(description = "卖家描述")
    private String description;
    @Size(max = 5000, message = "图片数据过长")
    @Schema(description = "图片相对路径组成的 JSON 数组字符串，如 []")
    private String images; // 数据库中是 JSON，这里作为 String 处理
    @DecimalMin(value = "0.01", message = "原价必须大于0")
    @Schema(description = "原价（元）")
    private BigDecimal originalPrice;
    @NotNull(message = "售价不能为空")
    @DecimalMin(value = "0.10", message = "售价至少为 0.10 元")
    @Schema(description = "售价（元），支持三期结算，最低 0.10 元", example = "2000.00")
    private BigDecimal price;
    @Schema(description = "商品状态：0 在售，1 已售，2 下架，4 交易锁定", accessMode = Schema.AccessMode.READ_ONLY)
    private Integer status;
    @Schema(description = "浏览次数", accessMode = Schema.AccessMode.READ_ONLY)
    private Integer viewCount;
    @Schema(description = "创建时间", accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createTime;

    @Schema(description = "发布者昵称", accessMode = Schema.AccessMode.READ_ONLY)
    private String publisherName;
    @Schema(description = "发布者头像", accessMode = Schema.AccessMode.READ_ONLY)
    private String publisherAvatar;
    @Schema(description = "分类名称", accessMode = Schema.AccessMode.READ_ONLY)
    private String categoryName;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Schema(description = "当前公示凭证摘要（非最新待审版本）。仅 VALID、EXPIRED 提供回执信息，其他状态不公开编号及文件。",
            accessMode = Schema.AccessMode.READ_ONLY, example = """
            {"status":"VALID","hasInspection":true,"isExpired":false,"reportId":7,"institution":"示例机构",
             "reportNo":"DEMO-07","inspectedAt":"2026-10-01T10:00:00","expiresAt":"2027-01-01T10:00:00",
             "fileUrl":"/api/inspections/7/file"}
            """)
    private Map<String,Object> inspection;
}