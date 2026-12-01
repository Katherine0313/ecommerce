package ecommerce.aftersale.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** ERP 集成：售后明细。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationAfterSaleItemVO {

    private Long id;
    private Long orderItemId;
    private Long productId;
    private Long skuId;
    private BigDecimal quantity;
    private BigDecimal refundAmount;
    private BigDecimal insuranceFee;
}
