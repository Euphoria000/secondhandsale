package com.campus.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class GoodsOrder {
    @Schema(description = "数字主键，供订单接口路径使用")
    private Long orderId;
    @Schema(description = "业务订单号")
    private String orderNo;
    @Schema(description = "买家主键")
    private Long buyerId;
    @Schema(description = "卖家主键")
    private Long sellerId;
    @Schema(description = "原商品主键，价格、标题和图片以下单快照为准")
    private Long goodsId;
    @Schema(description = "下单时的应付金额（元），非已付款标记")
    private BigDecimal amount;
    @Schema(description = "普通购买", allowableValues = {"0"})
    private Integer tradeType;
    @Schema(description = "5 进行中，2 已完成，3 已取消或已退款")
    private Integer status;
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
    @Schema(description = "付款截止时间，到达即失效")
    private LocalDateTime payDeadline;
    @Schema(description = "卖家发货单号，未发货时为空")
    private String trackingNo;
    @Schema(description = "买家验收时刻，三期计划的共同起点")
    private LocalDateTime acceptedAt;
    @Schema(description = "交易履约阶段，与商品质检属性无关", allowableValues = {"WAIT_PAYMENT","WAIT_SHIP","SHIPPED","SIGNED","RETENTION","COMPLETED","CANCELLED","REFUNDED"})
    private String tradeStage;
    @Schema(description = "已付款但尚未释放的金额（元），未付为零")
    private BigDecimal heldAmount = BigDecimal.ZERO;
    @Schema(description = "累计结算给卖家的金额（元）")
    private BigDecimal settledAmount = BigDecimal.ZERO;
    @Schema(description = "累计退回买家的金额（元）")
    private BigDecimal refundedAmount = BigDecimal.ZERO;
    @Schema(description = "下一期结算截止时间；未验收或已结清时为空")
    private LocalDateTime settlementDeadline;
    @Schema(description = "服务端并发版本号")
    private Integer versionNo = 0;
    @Schema(description = "快照商品标题")
    private String goodsTitle;
    @Schema(description = "快照商品图片 JSON 数组字符串")
    private String goodsImage;
    @Schema(description = "当前库存状态：0 在售，1 已售，2 下架，4 交易锁定")
    private Integer goodsStatus;
    @Schema(description = "买家昵称")
    private String buyerName;
    @Schema(description = "卖家昵称")
    private String sellerName;
}
