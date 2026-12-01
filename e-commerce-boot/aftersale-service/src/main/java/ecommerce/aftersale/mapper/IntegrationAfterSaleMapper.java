package ecommerce.aftersale.mapper;

import ecommerce.aftersale.dto.IntegrationAfterSaleRow;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** ERP 集成：只读已退款售后单。 */
public interface IntegrationAfterSaleMapper {

    List<IntegrationAfterSaleRow> listRefunded(@Param("orderNo") String orderNo,
                                               @Param("updatedAfter") LocalDateTime updatedAfter,
                                               @Param("afterId") long afterId,
                                               @Param("limit") int limit);

    IntegrationAfterSaleRow findRefundedByAfterSaleNo(@Param("afterSaleNo") String afterSaleNo);
}
