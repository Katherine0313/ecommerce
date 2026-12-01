package ecommerce.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** ERP 增量订单批次及下一页游标。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationOrderChangesVO {
    private List<IntegrationOrderVO> list;
    private LocalDateTime nextUpdatedAt;
    private Long nextId;
    private Boolean hasMore;
}
