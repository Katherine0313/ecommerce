package ecommerce.aftersale.mapper;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 售后域只负责写 ERP 集成事件 Outbox，发布由 order-service 统一执行。
 */
public interface IntegrationOutboxMapper {

    int insert(@Param("eventId") String eventId,
               @Param("eventType") String eventType,
               @Param("aggregateId") String aggregateId,
               @Param("orderStatus") Integer orderStatus,
               @Param("payload") String payload,
               @Param("now") LocalDateTime now);
}
