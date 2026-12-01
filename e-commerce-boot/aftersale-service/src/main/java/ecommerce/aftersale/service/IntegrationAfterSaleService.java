package ecommerce.aftersale.service;

import ecommerce.aftersale.vo.IntegrationAfterSalePageVO;
import ecommerce.aftersale.vo.IntegrationAfterSaleVO;

import java.time.LocalDateTime;

/** ERP 集成：售后只读查询。 */
public interface IntegrationAfterSaleService {

    IntegrationAfterSalePageVO list(String orderNo, LocalDateTime updatedAfter, long afterId, int limit);

    IntegrationAfterSaleVO getByAfterSaleNo(String afterSaleNo);
}
