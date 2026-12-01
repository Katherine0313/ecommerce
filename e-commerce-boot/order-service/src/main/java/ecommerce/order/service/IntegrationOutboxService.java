package ecommerce.order.service;

import java.time.LocalDateTime;

/**
 * ERP 集成事件本地 Outbox，只在业务事务内写表，不直接投递 MQ。
 */
public interface IntegrationOutboxService {
    String ORDER_PAID = "ORDER_PAID";
    String ORDER_CANCELLED = "ORDER_CANCELLED";
    String ORDER_REFUNDED = "ORDER_REFUNDED";

    void enqueue(String eventType, String orderNo, Integer orderStatus, LocalDateTime occurredAt);
}
