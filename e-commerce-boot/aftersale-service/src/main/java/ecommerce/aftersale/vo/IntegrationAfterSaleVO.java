package ecommerce.aftersale.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** ERP 集成：已退款售后单。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationAfterSaleVO {

    private Long id;
    private String afterSaleNo;
    private String refundNo;
    private String orderNo;
    private Long orderId;
    private String afterSaleType;
    private String status;
    private BigDecimal refundAmount;
    private String refundChannel;
    /** 子表 refunded_at → refund_at → 主表 updated_at */
    private LocalDateTime refundedAt;
    private List<IntegrationAfterSaleItemVO> items;
}
