package ecommerce.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** ERP 订单同步明细。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationOrderItemVO {
    private Long id;
    private Long productId;
    private Long skuId;
    private String skuCode;
    private String specJson;
    private String productName;
    private BigDecimal salesPrice;
    private BigDecimal originalPrice;
    private Integer quantity;
    private BigDecimal subTotal;
    private BigDecimal discountAmount;
    private BigDecimal insuranceFee;
    private String afterSaleStatus;
}
