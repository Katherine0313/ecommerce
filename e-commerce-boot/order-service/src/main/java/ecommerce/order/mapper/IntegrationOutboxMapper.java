package ecommerce.order.mapper;

import ecommerce.order.entity.IntegrationOutbox;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * ERP 集成事件 Outbox Mapper。
 */
public interface IntegrationOutboxMapper {

    int insert(IntegrationOutbox outbox);

    List<IntegrationOutbox> listPublishable(@Param("now") LocalDateTime now,
                                            @Param("limit") int limit,
                                            @Param("maxRetry") int maxRetry);

    int markSent(@Param("id") Long id, @Param("now") LocalDateTime now);

    int markFailed(@Param("id") Long id,
                   @Param("retryCount") int retryCount,
                   @Param("nextRetryTime") LocalDateTime nextRetryTime,
                   @Param("lastError") String lastError,
                   @Param("now") LocalDateTime now);
}
