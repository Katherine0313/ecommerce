package ecommerce.aftersale.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** ERP 集成：售后单查询行（含回落后的退款时间）。 */
@Data
public class IntegrationAfterSaleRow {

    private Long id;
    private String afterSaleNo;
    private String refundNo;
    private String orderNo;
    private Long orderId;
    private String afterSaleType;
    private String status;
    private BigDecimal refundAmount;
    private String refundChannel;
    private LocalDateTime refundedAt;
}
