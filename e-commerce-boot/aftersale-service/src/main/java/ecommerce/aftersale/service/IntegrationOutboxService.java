package ecommerce.aftersale.service;

import java.time.LocalDateTime;

/**
 * 售后域 ERP 集成事件 Outbox，与退款事务同库写入。
 */
public interface IntegrationOutboxService {
    String ORDER_REFUNDED = "ORDER_REFUNDED";

    void enqueue(String eventType, String orderNo, Integer orderStatus, LocalDateTime occurredAt);
}
