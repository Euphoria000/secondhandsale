package com.campus.pojo;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.IOException;

@Data
public class CreateOrderDTO {
    @Schema(description = "待购买的在售商品数字主键", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", example = "3")
    private Long goodsId;

    // 禁止 Jackson 将非整数（如 0.9）截断为普通购买类型 0。
    @JsonDeserialize(using = TradeTypeDeserializer.class)
    @Schema(description = "仅接受整数 0，必须明确传入", requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"0"}, example = "0")
    private Integer tradeType;

    public static class TradeTypeDeserializer extends JsonDeserializer<Integer> {
        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return context.reportInputMismatch(Integer.class, "tradeType 必须是整数 0");
            }
            return parser.getIntValue();
        }
    }
}
