package ecommerce.order.service;

import ecommerce.order.vo.IntegrationOrderChangesVO;
import ecommerce.order.vo.IntegrationOrderDigestPageVO;
import ecommerce.order.vo.IntegrationOrderVO;

import java.time.LocalDateTime;

/** ERP 订单集成查询。 */
public interface OrderIntegrationService {

    IntegrationOrderChangesVO listChanges(LocalDateTime updatedAfter, long afterId, int limit);

    IntegrationOrderDigestPageVO listCreatedBetween(LocalDateTime start, LocalDateTime end,
                                                    long afterId, int limit);

    IntegrationOrderVO getByOrderNo(String orderNo);
}
