package ecommerce.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class IntegrationOrderDigestVO {

    private Long id;
    private String orderNo;
    private Integer orderStatus;
    private BigDecimal payAmount;
    private BigDecimal originalAmount;
    private BigDecimal discountAmount;
    private BigDecimal insuranceTotal;
    private Integer itemCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
