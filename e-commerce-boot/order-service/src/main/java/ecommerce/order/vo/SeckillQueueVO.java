package ecommerce.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 秒杀下单排队回执。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillQueueVO {

    @Schema(description = "排队请求号，异步下单时用于轮询结果；同步链路（开关关闭）为空")
    private String requestId;
    @Schema(description = "QUEUED 排队中 / SUCCESS 已成功（同步链路直接成功）")
    private String status;
    @Schema(description = "同步链路直接下单成功时的订单号")
    private String orderNo;
}
