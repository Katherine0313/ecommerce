package ecommerce.order.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * ERP 集成事件 Outbox（integration_outbox 表）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationOutbox {
    private Long id;
    private String eventId;
    private String eventType;
    private String aggregateId;
    private Integer orderStatus;
    private String payload;
    private String status;
    private Integer retryCount;
    private LocalDateTime nextRetryTime;
    private String lastError;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
