package com.campus.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class GoodsCategory {
    @Schema(description = "分类主键；创建分类时由系统分配")
    private Long categoryId;
    @Schema(description = "分类名称")
    private String name;
    @Schema(description = "父分类主键，顶级为 0")
    private Long parentId;
    @Schema(description = "展示顺序，升序")
    private Integer sort;
    @Schema(description = "0 禁用，1 启用")
    private Integer status;
}