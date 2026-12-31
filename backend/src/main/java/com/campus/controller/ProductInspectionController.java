package com.campus.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.campus.pojo.PageResult;
import com.campus.common.Result;
import com.campus.exception.GlobalException;
import com.campus.service.ProductInspectionService;
import com.campus.service.InspectionFileStore;
import com.campus.service.InspectionJournal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
@Tag(name="商品质检凭证")
public class ProductInspectionController {
    private final ProductInspectionService inspections;
    private final InspectionJournal journal;
    public record Review(@Schema(allowableValues={"APPROVED","REJECTED"},description="审核凭证资料与商品的关联性") String decision,
                         @Schema(description="驳回时必填，最多 500 字") String remark,
                         @Schema(description="审核依据，仅管理员可见，最多 300 字") String basis) {}

    @PostMapping(value="/goods/{goodsId}/inspections",consumes="multipart/form-data")
    @Operation(summary="登记、更新或续期已有质检凭证",description="仅商品发布者。JPEG、PNG 或 PDF，最大 8 MiB。时间为本地 ISO 日期时间，允许历史已过期报告；同一商品只允许一条待审核记录。")
    public Result<Void> submit(@PathVariable long goodsId,@RequestParam String institution,@RequestParam String reportNo,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime inspectedAt,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime expiresAt,
            @RequestParam(required=false) String changeType, @RequestParam("file") MultipartFile file){
        inspections.register(goodsId,StpUtil.getLoginIdAsLong(),new ProductInspectionService.Submission(
                institution,reportNo,inspectedAt,expiresAt,changeType,InspectionFileStore.validate(file)));
        return Result.success();
    }
    @GetMapping("/goods/{goodsId}/inspections")
    @Operation(summary="查询本商品的凭证历史",description="仅发布者。按提交顺序倒序，含审核结果、备注和文件访问路径。")
    public Result<List<Map<String,Object>>> history(@PathVariable long goodsId){
        return Result.success(inspections.history(goodsId,StpUtil.getLoginIdAsLong()));
    }
    @GetMapping("/inspections/{reportId}/trace")
    @Operation(summary="查询商品凭证变更时间线",description="由任一版本定位所属商品，按事件顺序返回所有版本的操作记录。仅本人卖家及管理员，卖家不获取操作人身份。升级前的历史不补造事件。")
    public Result<List<InspectionJournal.Event>> trace(@PathVariable long reportId){
        return Result.success(journal.trace(reportId,StpUtil.getLoginIdAsLong(),StpUtil.hasRole("admin")));
    }
    @PostMapping("/goods/{goodsId}/inspections/{reportId}/revoke")
    @Operation(summary="卖家撤回待审或撤下公示",description="仅发布者可撤销自己商品待审核或已通过的凭证；保留历史，不覆盖订单快照。")
    public Result<Void> revoke(@PathVariable long goodsId,@PathVariable long reportId,@RequestParam(required=false) String reason,
                               @RequestParam(required=false) String expectedState){
        inspections.revoke(goodsId,reportId,StpUtil.getLoginIdAsLong(),false,reason,expectedState);return Result.success();
    }
    @GetMapping("/admin/inspections")
    @Operation(summary="分页查询凭证审核记录",description="按提交倒序。审核通过的记录按服务器时间进一步区分 VALID 和 EXPIRED。")
    public Result<PageResult<Map<String,Object>>> list(@RequestParam(required=false) String status,
              @RequestParam(required=false) String keyword,@RequestParam(required=false) Long goodsId,
              @RequestParam(defaultValue="1") int pageNum,@RequestParam(defaultValue="10") int pageSize){
        return Result.success(inspections.list(status,keyword,goodsId,pageNum,pageSize));
    }
    @PostMapping("/admin/inspections/{reportId}/review")
    @Operation(summary="审核商品凭证",description="仅处理待审凭证，禁止审核本人发布的商品。通过不代表平台出具质量结论。")
    public Result<Void> review(@PathVariable long reportId,@RequestBody Review body){
        inspections.review(reportId,StpUtil.getLoginIdAsLong(),body.decision(),body.remark(),body.basis());return Result.success();
    }
    @PostMapping("/admin/inspections/{reportId}/revoke")
    @Operation(summary="管理员作废凭证",description="不可作废本人发布的商品凭证，不改变订单或资金。")
    public Result<Void> invalidate(@PathVariable long reportId,@RequestParam(required=false) String reason,
                               @RequestParam(required=false) String expectedState){
        inspections.revoke(null,reportId,StpUtil.getLoginIdAsLong(),true,reason,expectedState);return Result.success();
    }
    @GetMapping(value="/inspections/{reportId}/file",produces={"image/jpeg","image/png","application/pdf"})
    @Operation(summary="查看或下载凭证",description="当前审核通过的凭证可公开，过期时有明确标识；其他版本仅发布者或管理员可读。返回二进制，文件不存在或未公开时 HTTP 404。")
    public ResponseEntity<byte[]> file(@PathVariable long reportId){
        boolean logged=StpUtil.isLogin();
        try {
            var doc=inspections.file(reportId,logged?StpUtil.getLoginIdAsLong():null,logged && StpUtil.hasRole("admin"));
            String mode="pdf".equals(doc.extension())?"attachment":"inline";
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(doc.mediaType())).cacheControl(CacheControl.noStore())
                    .header("Content-Security-Policy","sandbox; default-src 'none'").header("X-Content-Type-Options","nosniff")
                    .header(HttpHeaders.CONTENT_DISPOSITION,mode+"; filename=\"report-"+reportId+"."+doc.extension()+"\"").body(doc.bytes());
        }catch(GlobalException ex){return ResponseEntity.status(ex.getCode()).cacheControl(CacheControl.noStore()).build();}
    }
}
