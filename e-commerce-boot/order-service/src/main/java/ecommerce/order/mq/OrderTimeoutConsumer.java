package ecommerce.order.mq;

import ecommerce.order.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 超时关单消费者：延迟消息到期后校验订单状态，仍是待付款且已过期才关闭。
 * <p>
 * 消息重复投递是常态（重试、DLX 回投），关单逻辑本身幂等：状态已变更则直接跳过。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "mq.order.timeout.enabled", havingValue = "true", matchIfMissing = true)
public class OrderTimeoutConsumer {

    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    public OrderTimeoutConsumer(OrderService orderService, ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = MqConstants.ORDER_TIMEOUT_QUEUE)
    public void onOrderTimeout(String payload) {
        OrderTimeoutMessage message;
        try {
            message = objectMapper.readValue(payload, OrderTimeoutMessage.class);
        } catch (Exception e) {
            // 报文坏了重试也没用，直接转死信
            log.error("延迟关单消息解析失败，转死信：{}", payload, e);
            throw new IllegalArgumentException("延迟关单消息格式错误", e);
        }
        if (message.orderId() == null) {
            log.error("延迟关单消息缺少 orderId，转死信：{}", payload);
            throw new IllegalArgumentException("延迟关单消息缺少 orderId");
        }
        boolean closed = orderService.closeExpiredPendingPayOrder(message.orderId());
        log.info("延迟关单消息处理完成 orderNo={}, closed={}", message.orderNo(), closed);
    }
}
