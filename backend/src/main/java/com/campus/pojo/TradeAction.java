package com.campus.pojo;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.io.IOException;

@Schema(name="Action",description="只提交业务动作，不接受客户端指定金额、时间或操作人")
public record TradeAction(
        @Schema(description="当前允许的操作", allowableValues={"PAY","SHIP","SIGN","ACCEPT","CANCEL","DEMO_DUE"},example="PAY")
        @NotBlank(message="请指定动作")
        @Pattern(regexp="PAY|SHIP|SIGN|ACCEPT|CANCEL|DEMO_DUE", message="未知交易动作") String action,
        @Schema(description="仅 SHIP 必填；物流单号 1–64 字符")
        @Size(max=64,message="物流单号最长 64 字符") String trackingNo,
        @Schema(description="仅 DEMO_DUE 必填：下一期待结算的期号（2 或 3），重复请求不会结算后续期次",example="2")
        @JsonDeserialize(using=StageNumberDeserializer.class) Integer expectedStageNo) {

    public static class StageNumberDeserializer extends JsonDeserializer<Integer> {
        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return context.reportInputMismatch(Integer.class,"expectedStageNo 必须是整数");
            }
            return parser.getIntValue();
        }
    }
}
