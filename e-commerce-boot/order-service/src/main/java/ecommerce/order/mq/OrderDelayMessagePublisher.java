package ecommerce.order.mq;

import ecommerce.order.entity.Order;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

/**
 * 延迟关单消息发布器。
 * <p>
 * 下单事务内调用：消息注册到 afterCommit 再发，避免消费端读到未提交的订单。
 * 投递失败只记日志，不影响下单本身——超时轮询任务仍会兜底关单。
 */
@Slf4j
@Component
public class OrderDelayMessagePublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public OrderDelayMessagePublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper,
                                      @Value("${mq.order.timeout.enabled:true}") boolean enabled) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    /** 投递 30 分钟延迟关单消息（延迟队列配置关闭时直接跳过，由轮询兜底） */
    public void publish(Order order) {
        if (!enabled) {
            return;
        }
        OrderTimeoutMessage message = new OrderTimeoutMessage(order.getId(), order.getOrderNo());
        Runnable send = () -> {
            try {
                rabbitTemplate.convertAndSend(MqConstants.EVENT_EXCHANGE, MqConstants.ORDER_UNPAID_DELAY_KEY,
                        objectMapper.writeValueAsString(message));
            } catch (Exception e) {
                log.warn("延迟关单消息投递失败 orderNo={}，依赖轮询兜底: {}", order.getOrderNo(), e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}
