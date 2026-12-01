package ecommerce.order.mq;

import ecommerce.order.entity.IntegrationOutbox;
import ecommerce.order.mapper.IntegrationOutboxMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 独立扫描本地 Outbox 并发布 ERP 订单事件；confirm 回调在 Rabbit 客户端线程更新状态。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "integration.outbox.enabled", havingValue = "true")
public class IntegrationOutboxPublisher {

    private static final int BATCH_SIZE = 100;
    private static final int MAX_RETRY = 10;
    private static final long BASE_RETRY_SECONDS = 30;
    private static final long MAX_RETRY_SECONDS = 1800;

    private final IntegrationOutboxMapper outboxMapper;
    private final RabbitTemplate rabbitTemplate;
    private final ConcurrentMap<String, IntegrationOutbox> pending = new ConcurrentHashMap<>();

    /**
     * 使用订单集成专用 ConnectionFactory（/erp vhost），与秒杀的 /ecommerce 隔离。
     */
    public IntegrationOutboxPublisher(IntegrationOutboxMapper outboxMapper,
                                      @Qualifier("integrationConnectionFactory") ConnectionFactory connectionFactory) {
        this.outboxMapper = outboxMapper;
        // 独立模板避免覆盖 SeckillMessageProducer 在共享模板上注册的回调。
        this.rabbitTemplate = new RabbitTemplate(connectionFactory);
        this.rabbitTemplate.setMandatory(true);
        this.rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            String eventId = correlationData == null ? null : correlationData.getId();
            IntegrationOutbox event = eventId == null ? null : pending.remove(eventId);
            if (event == null) {
                return;
            }
            if (ack) {
                markSent(event);
            } else {
                markFailed(event, cause == null || cause.isBlank() ? "broker nack" : cause);
            }
        });
        this.rabbitTemplate.setReturnsCallback(returned -> {
            String eventId = returned.getMessage().getMessageProperties().getMessageId();
            IntegrationOutbox event = eventId == null ? null : pending.remove(eventId);
            String error = "unroutable: " + returned.getReplyCode() + " " + returned.getReplyText();
            if (event != null) {
                markFailed(event, error);
            } else {
                log.error("订单集成事件路由失败 eventId={}, exchange={}, routingKey={}, error={}",
                        eventId, returned.getExchange(), returned.getRoutingKey(), error);
            }
        });
    }

    @Scheduled(fixedDelayString = "${integration.outbox.publish-delay:5000}")
    public void publishPending() {
        List<IntegrationOutbox> events;
        try {
            events = outboxMapper.listPublishable(LocalDateTime.now(), BATCH_SIZE, MAX_RETRY);
        } catch (Exception e) {
            log.error("扫描订单集成 Outbox 失败", e);
            return;
        }
        for (IntegrationOutbox event : events) {
            if (pending.putIfAbsent(event.getEventId(), event) != null) {
                continue;
            }
            try {
                CorrelationData correlationData = new CorrelationData(event.getEventId());
                rabbitTemplate.convertAndSend(
                        IntegrationOutboxMqConfig.ORDER_EXCHANGE,
                        IntegrationOutboxMqConfig.ORDER_ROUTING_KEY,
                        event.getPayload(),
                        message -> {
                            MessageProperties props = message.getMessageProperties();
                            props.setMessageId(event.getEventId());
                            props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                            return message;
                        },
                        correlationData);
            } catch (Exception e) {
                if (pending.remove(event.getEventId(), event)) {
                    markFailed(event, e.toString());
                }
            }
        }
    }

    private void markSent(IntegrationOutbox event) {
        try {
            outboxMapper.markSent(event.getId(), LocalDateTime.now());
            log.debug("订单集成事件发布成功 eventId={}, orderNo={}", event.getEventId(), event.getAggregateId());
        } catch (Exception e) {
            // 不放入内存重试：下轮仍会扫到非 SENT 记录，以 eventId 支持消费端幂等。
            log.error("订单集成事件已确认但更新 SENT 失败 eventId={}, orderNo={}",
                    event.getEventId(), event.getAggregateId(), e);
        }
    }

    private void markFailed(IntegrationOutbox event, String error) {
        int retryCount = (event.getRetryCount() == null ? 0 : event.getRetryCount()) + 1;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextRetryTime = retryCount >= MAX_RETRY ? null : now.plusSeconds(retryDelaySeconds(retryCount));
        String lastError = error == null || error.isBlank() ? "unknown publish error" : error;
        if (lastError.length() > 1000) {
            lastError = lastError.substring(0, 1000);
        }
        try {
            outboxMapper.markFailed(event.getId(), retryCount, nextRetryTime, lastError, now);
        } catch (Exception e) {
            log.error("更新订单集成 Outbox 失败状态异常 eventId={}, orderNo={}",
                    event.getEventId(), event.getAggregateId(), e);
        }
        if (retryCount >= MAX_RETRY) {
            log.error("订单集成事件达到最大重试次数，转为 FAILED eventId={}, orderNo={}, error={}",
                    event.getEventId(), event.getAggregateId(), lastError);
        } else {
            log.warn("订单集成事件发布失败 eventId={}, orderNo={}, retryCount={}, nextRetryTime={}, error={}",
                    event.getEventId(), event.getAggregateId(), retryCount, nextRetryTime, lastError);
        }
    }

    private long retryDelaySeconds(int retryCount) {
        long delay = BASE_RETRY_SECONDS * (1L << Math.min(Math.max(retryCount - 1, 0), 10));
        return Math.min(delay, MAX_RETRY_SECONDS);
    }
}
