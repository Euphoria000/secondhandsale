package com.campus.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** 统一描述鉴权、响应和 JDBC 返回的动态字段；实际权限由控制器与服务校验。 */
@Configuration
public class OpenApiConfig {
    private static final String TOKEN = "SaToken";
    private static final Set<String> PUBLIC = Set.of("/api/user/login", "/api/user/register", "/api/user/logout",
            "/api/category/list", "/api/goods/list", "/api/goods/detail/{id}", "/api/comment/list/{goodsId}");

    @Bean
    OpenAPI tradeApi() {
        return new OpenAPI().info(new Info().title("验享购 · 二手交易平台 API").version("2.1.0")
                .description("先登录，再将 data.token 原值填入 Authorization（不加 Bearer）。HTTP 200 仍需检查 code：200 成功，400 参数，401 未登录，403 无权限，404 对象不存在，409 阶段或版本冲突，500 其他业务或系统错误。金额单位为元。支付与物流为模拟。商品凭证由卖家上传、管理员审核，不影响履约和三期结算。"))
                .components(new Components().addSecuritySchemes(TOKEN,new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name("Authorization")
                        .description("填写登录接口返回的 data.token 原值")));
    }

    @Bean
    OpenApiCustomizer describeTrade() {
        return api -> {
            api.getPaths().forEach((path,item) -> item.readOperations().forEach(op -> describe(path,op)));
            Components c = api.getComponents();
            var schemas = c.getSchemas();
            if (schemas.containsKey("ResultMapStringString")) {
                schemas.get("ResultMapStringString").addProperty("data",new ObjectSchema().description("会话信息")
                        .addProperty("token",text("Authorization 请求头原值")));
            }
            if (!schemas.containsKey("Detail")) return;
            var detail = schemas.get("Detail");
            var summary = new ObjectSchema().description("可选商品质检信息。未公示状态仅返回状态和布尔属性。")
                    .addProperty("status",new StringSchema()._enum(List.of("NONE","PENDING","VALID","EXPIRED","REJECTED","REVOKED")))
                    .addProperty("hasInspection",new BooleanSchema().description("存在可公开查看的已审核记录，含过期"))
                    .addProperty("isExpired",new BooleanSchema().description("已审核且到期"))
                    .addProperty("versionNo",new IntegerSchema().description("本商品凭证版本，旧订单可能缺省"))
                    .addProperty("reportId",new IntegerSchema().format("int64"))
                    .addProperty("institution",text("出具机构")).addProperty("reportNo",text("外部编号"))
                    .addProperty("inspectedAt",text("质检时间")).addProperty("expiresAt",text("有效期截止"))
                    .addProperty("fileUrl",text("权限受控的文件访问路径"));
            c.addSchemas("InspectionSummary",summary);
            for (String type:List.of("GoodsInfo","Snapshot")) {
                if(schemas.containsKey(type)) schemas.get(type).addProperty("inspection",new Schema<>().$ref("#/components/schemas/InspectionSummary"));
            }
            var report = new ObjectSchema().description("凭证管理视图，仅卖家或管理员可查原件及审核意见")
                    .addProperty("versionNo",new IntegerSchema().description("本商品凭证版本，旧订单可能缺省"))
                    .addProperty("reportId",new IntegerSchema().format("int64")).addProperty("goodsId",new IntegerSchema().format("int64"))
                    .addProperty("goodsTitle",text("商品标题")).addProperty("sellerId",new IntegerSchema().format("int64"))
                    .addProperty("institution",text("出具机构")).addProperty("reportNo",text("外部编号"))
                    .addProperty("inspectedAt",text("质检日期")).addProperty("expiresAt",text("有效截止时间"))
                    .addProperty("createdAt",text("提交日期")).addProperty("reviewedAt",text("审核日期"))
                    .addProperty("status",text("PENDING / VALID / EXPIRED / REJECTED / REVOKED"))
                    .addProperty("remark",text("对提交人的审核意见")).addProperty("fileUrl",text("文件阅读链接"))
                    .addProperty("hasInspection",new BooleanSchema()).addProperty("isExpired",new BooleanSchema());
            report.addProperty("published",new BooleanSchema().description("是否当前公示"))
                    .addProperty("previousReportId",new IntegerSchema().format("int64"))
                    .addProperty("registeredTitle",text("登记时商品标题，旧数据为空"))
                    .addProperty("channel",text("SELLER_UPLOAD / LEGACY"))
                    .addProperty("changeType",text("INITIAL / UPDATE / RENEWAL / LEGACY"))
                    .addProperty("reviewBasis",text("内部依据，仅管理员"))
                    .addProperty("goodsDescription",text("当前商品说明，仅管理员"))
                    .addProperty("reviewerId",new IntegerSchema().format("int64"))
                    .addProperty("revokedBy",new IntegerSchema().format("int64"))
                    .addProperty("revokedAt",text("撤销时间")).addProperty("revokeReason",text("撤回、撤下或作废原因"));
            c.addSchemas("InspectionRecord", report);
            var records = new ArraySchema().items(new Schema<>().$ref("#/components/schemas/InspectionRecord"));
            if(schemas.containsKey("ResultListMapStringObject")) schemas.get("ResultListMapStringObject").addProperty("data",records);
            if(schemas.containsKey("PageResultMapStringObject")) schemas.get("PageResultMapStringObject").addProperty("list",records);
            detail.addProperty("ledger",new ArraySchema().description("资金流水，按写入顺序排列")
                    .items(new ObjectSchema().addProperty("record_no",text("唯一流水号"))
                            .addProperty("record_type",text("HOLD 冻结，RELEASE 放款，REFUND 退款"))
                            .addProperty("amount",new NumberSchema().description("本笔金额（元）"))
                            .addProperty("receiver_type",text("PLATFORM / SELLER / BUYER"))
                            .addProperty("remark",text("流水摘要")).addProperty("created_time",text("入账时间"))));
            detail.addProperty("events",new ArraySchema().description("交易事件，时间正序")
                    .items(new ObjectSchema().addProperty("event_type",text("交易动作或系统事件"))
                            .addProperty("actor_role",text("BUYER / SELLER / ADMIN / SYSTEM"))
                            .addProperty("detail",text("事件描述")).addProperty("created_time",text("事件时间"))));
            detail.addProperty("actions",new ArraySchema().description("当前用户可用动作；DEMO_DUE 仅限演示管理员")
                    .items(new StringSchema()._enum(List.of("PAY","SHIP","SIGN","ACCEPT","CANCEL","DEMO_DUE"))));
        };
    }

    private static Schema<?> text(String description) {
        return new StringSchema().description(description);
    }

    private void describe(String path, Operation op) {
        boolean optional = path.equals("/api/inspections/{reportId}/file") || path.equals("/api/favorite/check") || path.equals("/api/user/logout");
        String role = path.startsWith("/api/admin/") ? "管理员" : optional ? "可选登录" : PUBLIC.contains(path) ? "公开" : "需登录";
        if (optional) op.addSecurityItem(new SecurityRequirement());
        if (optional || !PUBLIC.contains(path)) op.addSecurityItem(new SecurityRequirement().addList(TOKEN));
        op.setDescription("【" + role + "】" + op.getDescription());
        if (op.getParameters()!=null) op.getParameters().forEach(p -> p.setDescription(switch (p.getName()) {
            case "id" -> path.contains("/order/") ? "订单数字主键 orderId，不是业务订单号" : "商品数字主键";
            case "expectedState" -> "撤销前预期状态 PENDING 或 APPROVED，防止并发审核后误撤下";
            case "reason" -> "撤回、撤下或作废原因，最多200字";
            case "reportId" -> "凭证记录主键";
            case "goodsId" -> "商品主键";
            case "categoryId" -> "分类主键";
            case "userId" -> "用户主键";
            case "pageNum" -> "页码，从 1 开始";
            case "pageSize" -> "每页数量，默认 10，上限 100";
            case "days" -> "近几天，默认 7，最多 30";
            case "keyword" -> "搜索关键字";
            case "status" -> path.contains("/inspections") ? "PENDING / VALID / EXPIRED / REJECTED / REVOKED / PUBLISHED / ARCHIVED；省略为全部"
                    : path.contains("/order/") ? "2 完成，3 取消或退款，5 交易中；省略为全部"
                    : path.contains("/goods/") ? "0 在售，2 下架" : "0 停用，1 启用";
            default -> p.getName();
        }));
        var ok = op.getResponses().get("200");
        if(path.equals("/api/inspections/{reportId}/file")) {
            if(ok!=null) {
                ok.setDescription("当前有效或已过期的已审核版本可公开查看；PDF 下载，图片可预览");
                var content = new Content();
                for(String mime:List.of("image/jpeg","image/png","application/pdf"))
                    content.addMediaType(mime,new MediaType().schema(new StringSchema().format("binary")));
                ok.setContent(content);
                op.getResponses().addApiResponse("404",new io.swagger.v3.oas.models.responses.ApiResponse().description("未公开或文件不存在"));
            }
            return;
        }
        if (ok!=null) ok.setDescription("统一响应：以 code=200 为成功标志，失败请读取 code 和 msg");
        if (op.getRequestBody()==null) return;
        op.getRequestBody().setRequired(true);
        if(path.equals("/api/goods/{goodsId}/inspections")) {
            var form = new ObjectSchema().addProperty("institution",text("出具机构，最长100字符"))
                    .addProperty("reportNo",text("报告编号，最长64字符"))
                    .addProperty("inspectedAt",text("质检本地时间，例如 2026-12-01T10:00:00"))
                    .addProperty("expiresAt",text("截止时间，必须晚于质检时间"))
                    .addProperty("changeType",text("首次可省略，再次提交默认 UPDATE；续期为 RENEWAL"))
                    .addProperty("file",new StringSchema().format("binary"));
            form.setRequired(List.of("institution","reportNo","inspectedAt","expiresAt","file"));
            op.getRequestBody().setContent(new Content().addMediaType("multipart/form-data",new MediaType().schema(form)));
            if(op.getParameters()!=null) op.setParameters(op.getParameters().stream().filter(x->"path".equals(x.getIn())).toList());
            return;
        }
        var body=op.getRequestBody().getContent().get("application/json");
        if (body==null) return;
        Object example = switch (path) {
            case "/api/user/login" -> Map.of("studentNo","20220002","password","替换为登录密码");
            case "/api/user/register" -> Map.of("studentNo","demo001","nickname","演示用户","password","替换为新密码");
            case "/api/user/update" -> Map.of("nickname","演示用户");
            case "/api/user/updatePassword" -> Map.of("oldPassword","替换为原密码","newPassword","替换为新密码");
            case "/api/goods/list", "/api/admin/goods/list" -> Map.of("pageNum",1,"pageSize",10,"sortType",0);
            case "/api/goods/publish" -> Map.of("categoryId",1,"title","二手手机 256 GB","description","机身有轻微使用痕迹","images","[]","price",2000);
            case "/api/goods/update" -> Map.of("goodsId",1,"categoryId",1,"title","二手手机 256 GB","description","机身有轻微使用痕迹","price",1999);
            case "/api/comment/add" -> Map.of("goodsId",3,"content","请问有原包装吗？");
            case "/api/admin/category/create" -> Map.of("name","摄影器材","sort",7);
            case "/api/admin/category/update" -> Map.of("categoryId",7,"name","摄影设备","sort",7,"status",1);
            case "/api/order/create" -> Map.of("goodsId",3,"tradeType",0);
            case "/api/order/{id}/trade" -> Map.of("action","PAY");
            case "/api/admin/inspections/{reportId}/review" -> Map.of("decision","APPROVED","remark","已核对凭证归属","basis","原件编号与商品标识一致");
            default -> null;
        };
        if (example!=null) body.setExample(example);
    }
}
