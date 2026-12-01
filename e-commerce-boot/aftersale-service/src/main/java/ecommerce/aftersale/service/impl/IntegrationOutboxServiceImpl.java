package ecommerce.aftersale.service.impl;

import ecommerce.aftersale.mapper.IntegrationOutboxMapper;
import ecommerce.aftersale.service.IntegrationOutboxService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class IntegrationOutboxServiceImpl implements IntegrationOutboxService {

    private static final DateTimeFormatter OCCURRED_AT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final IntegrationOutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;

    @Value("${integration.outbox.enabled:false}")
    private boolean enabled;

    public IntegrationOutboxServiceImpl(IntegrationOutboxMapper outboxMapper, ObjectMapper objectMapper) {
        this.outboxMapper = outboxMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public void enqueue(String eventType, String orderNo, Integer orderStatus, LocalDateTime occurredAt) {
        if (!enabled) {
            return;
        }
        String eventId = UUID.randomUUID().toString();
        IntegrationOrderEvent event = new IntegrationOrderEvent(eventId, eventType, "ECOMMERCE", orderNo,
                orderStatus, occurredAt.format(OCCURRED_AT_FORMAT), 1);
        try {
            outboxMapper.insert(eventId, eventType, orderNo, orderStatus,
                    objectMapper.writeValueAsString(event), occurredAt);
        } catch (Exception e) {
            throw new IllegalStateException("写入订单集成 Outbox 失败: " + orderNo, e);
        }
    }

    private record IntegrationOrderEvent(String eventId, String eventType, String sourceSystem,
                                         String orderNo, Integer orderStatus, String occurredAt, int version) {
    }
}
