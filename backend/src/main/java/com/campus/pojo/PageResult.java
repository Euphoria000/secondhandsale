package com.campus.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.util.List;

@Data
public class PageResult<T> {
    @Schema(description = "匹配的记录总数")
    private long total;
    @Schema(description = "当前页记录")
    private List<T> list;
    
    public PageResult(long total, List<T> list) {
        this.total = total;
        this.list = list;
    }
}