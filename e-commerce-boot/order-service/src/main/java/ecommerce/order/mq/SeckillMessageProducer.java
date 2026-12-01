package ecommerce.order.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 秒杀下单消息生产者。
 * <p>
 * 消息体用 JSON 字符串发送，不依赖 AMQP 的类型头（避免 Jackson 2/3 转换器耦合），
 * 在 RabbitMQ 管理台也能直接看到内容。发送带 correlationId，用于 confirm 回调定位。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "seckill.async.enabled", havingValue = "true", matchIfMissing = true)
public class SeckillMessageProducer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public SeckillMessageProducer(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        // 投递确认：ack=false 说明消息没到交换机（broker 拒收 / 连接中断），必须能看见
        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            String eventId = correlationData == null ? "-" : correlationData.getId();
            if (ack) {
                log.debug("秒杀消息已到达交换机 eventId={}", eventId);
            } else {
                log.error("秒杀消息投递失败 eventId={}，原因：{}", eventId, cause);
            }
        });
        // 路由失败（交换机没有匹配队列）会回调这里，而不是静默丢弃
        rabbitTemplate.setReturnsCallback(returned -> log.error(
                "秒杀消息无法路由：exchange={}, routingKey={}, replyText={}",
                returned.getExchange(), returned.getRoutingKey(), returned.getReplyText()));
    }

    /**
     * 投递异步下单消息。
     *
     * @return true 表示已交给客户端发送（最终确认见 confirm 日志）
     */
    public boolean send(SeckillOrderMessage message) {
        try {
            String payload = objectMapper.writeValueAsString(message);
            CorrelationData correlationData = new CorrelationData(message.eventId());
            rabbitTemplate.convertAndSend(
                    MqConstants.EVENT_EXCHANGE,
                    MqConstants.SECKILL_ORDER_CREATE_KEY,
                    payload,
                    msg -> {
                        MessageProperties props = msg.getMessageProperties();
                        props.setMessageId(message.eventId());
                        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                        return msg;
                    },
                    correlationData);
            return true;
        } catch (Exception e) {
            log.error("秒杀消息发送异常 couponId={}, userId={}", message.couponId(), message.userId(), e);
            return false;
        }
    }
}
