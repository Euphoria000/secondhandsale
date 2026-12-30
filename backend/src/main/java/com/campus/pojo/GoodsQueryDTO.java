package com.campus.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class GoodsQueryDTO {
    @Schema(description = "标题或描述关键字")
    private String keyword;
    @Schema(description = "分类主键；创建分类时由系统分配")
    private Long categoryId;
    @Schema(description = "0 最新，1 价格升序，2 浏览量降序")
    private Integer sortType; // 0-最新, 1-价格最低, 2-热度最高
    @Schema(description = "页码，从 1 开始")
    private Integer pageNum = 1;
    @Schema(description = "每页 1 至 100 条，默认 10")
    private Integer pageSize = 10;
    @Schema(description = "用户主键")
    private Long userId; // 发布者ID过滤
    @Schema(description = "-1 全部，0 在售，1 已售，2 下架，4 交易锁定")
    private Integer status; // -1 全部，0 在售，1 已售出，2 已下架，4 交易锁定

    /**
     * 获取校正后的页码（防止负数或0）
     */
    @Schema(hidden = true)
    public int getSafePageNum() {
        if (pageNum == null || pageNum < 1) {
            return 1;
        }
        return pageNum;
    }

    /**
     * 获取校正后的每页条数（限制 1~100）
     */
    @Schema(hidden = true)
    public int getSafePageSize() {
        if (pageSize == null || pageSize < 1) {
            return 10;
        }
        if (pageSize > 100) {
            return 100;
        }
        return pageSize;
    }
}
