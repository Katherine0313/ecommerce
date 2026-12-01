package ecommerce.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** ERP 订单同步主单及完整明细，时间字段沿用全局 Jackson 格式。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationOrderVO {
    private Long id;
    private String orderNo;
    private Long userId;
    private BigDecimal payAmount;
    private BigDecimal originalAmount;
    private BigDecimal discountAmount;
    private BigDecimal couponAmount;
    private String payType;
    private Integer orderStatus;
    private String remark;
    private String consignee;
    private String phone;
    private String region;
    private String detailAddress;
    private LocalDateTime createdAt;
    private LocalDateTime payAt;
    private LocalDateTime updatedAt;
    private List<IntegrationOrderItemVO> items;
}
