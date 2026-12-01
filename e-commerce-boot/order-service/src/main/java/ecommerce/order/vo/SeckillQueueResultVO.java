package ecommerce.order.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 秒杀排队结果（前端轮询）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeckillQueueResultVO {

    @Schema(description = "QUEUED 排队中 / SUCCESS 下单成功 / FAILED 下单失败")
    private String status;
    @Schema(description = "下单成功时的订单号")
    private String orderNo;
    @Schema(description = "失败原因")
    private String message;
}
