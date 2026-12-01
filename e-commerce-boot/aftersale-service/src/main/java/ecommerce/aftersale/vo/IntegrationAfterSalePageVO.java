package ecommerce.aftersale.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** ERP 集成：售后游标分页。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationAfterSalePageVO {

    private List<IntegrationAfterSaleVO> records;
    private Long nextAfterId;
}
