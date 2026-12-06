package ecommerce.order.mq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 待付款超时关单的延迟消息拓扑（TTL + DLX，不依赖延迟插件）。
 * <p>
 * 链路：下单 → order.unpaid.delay.30（30 分钟 TTL）→ 到期转 order.timeout.queue
 * → 消费端校验状态后关单；处理失败重试耗尽进 order.timeout.dlq 人工排查。
 * 交换机与 SeckillMqConfig 声明的是同一物理交换机，Bean 名不同、参数一致，重复声明幂等。
 */
@Configuration
@ConditionalOnProperty(name = "mq.order.timeout.enabled", havingValue = "true", matchIfMissing = true)
public class OrderTimeoutMqConfig {

    /** 队列级 TTL：30 分钟，与 OrderServiceImpl 的待付款超时时长保持一致 */
    private static final int DELAY_MILLIS = 30 * 60 * 1000;

    @Bean
    public TopicExchange orderEventExchange() {
        return new TopicExchange(MqConstants.EVENT_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange orderDlxExchange() {
        return new DirectExchange(MqConstants.DLX_EXCHANGE, true, false);
    }

    /** 延迟队列只负责等 TTL，没有消费者；到期后按死信路由转 order.timeout */
    @Bean
    public Queue orderUnpaidDelayQueue() {
        return QueueBuilder.durable(MqConstants.ORDER_UNPAID_DELAY_QUEUE)
                .ttl(DELAY_MILLIS)
                .deadLetterExchange(MqConstants.EVENT_EXCHANGE)
                .deadLetterRoutingKey(MqConstants.ORDER_TIMEOUT_KEY)
                .build();
    }

    /** 关单队列：消费失败重试耗尽后转死信 */
    @Bean
    public Queue orderTimeoutQueue() {
        return QueueBuilder.durable(MqConstants.ORDER_TIMEOUT_QUEUE)
                .deadLetterExchange(MqConstants.DLX_EXCHANGE)
                .deadLetterRoutingKey(MqConstants.ORDER_TIMEOUT_DEAD_KEY)
                .build();
    }

    @Bean
    public Queue orderTimeoutDlq() {
        return QueueBuilder.durable(MqConstants.ORDER_TIMEOUT_DLQ).build();
    }

    @Bean
    public Binding orderUnpaidDelayBinding(Queue orderUnpaidDelayQueue, TopicExchange orderEventExchange) {
        return BindingBuilder.bind(orderUnpaidDelayQueue)
                .to(orderEventExchange)
                .with(MqConstants.ORDER_UNPAID_DELAY_KEY);
    }

    @Bean
    public Binding orderTimeoutBinding(Queue orderTimeoutQueue, TopicExchange orderEventExchange) {
        return BindingBuilder.bind(orderTimeoutQueue)
                .to(orderEventExchange)
                .with(MqConstants.ORDER_TIMEOUT_KEY);
    }

    @Bean
    public Binding orderTimeoutDlqBinding(Queue orderTimeoutDlq, DirectExchange orderDlxExchange) {
        return BindingBuilder.bind(orderTimeoutDlq)
                .to(orderDlxExchange)
                .with(MqConstants.ORDER_TIMEOUT_DEAD_KEY);
    }
}
