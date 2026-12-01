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
 * 秒杀消息基础设施：交换机 / 队列 / 死信 / 绑定。
 * <p>
 * 仅在 seckill.async.enabled=true 时加载，关闭开关后这些 Bean 与监听器都不存在，
 * broker 故障时可一键切回同步链路。
 */
@Configuration
@ConditionalOnProperty(name = "seckill.async.enabled", havingValue = "true", matchIfMissing = true)
public class SeckillMqConfig {

    @Bean
    public TopicExchange eventExchange() {
        return new TopicExchange(MqConstants.EVENT_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(MqConstants.DLX_EXCHANGE, true, false);
    }

    /** 秒杀下单队列：重试耗尽 / 被拒绝的消息转投死信交换机 */
    @Bean
    public Queue seckillOrderQueue() {
        return QueueBuilder.durable(MqConstants.SECKILL_ORDER_QUEUE)
                .deadLetterExchange(MqConstants.DLX_EXCHANGE)
                .deadLetterRoutingKey(MqConstants.DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue seckillOrderDlq() {
        return QueueBuilder.durable(MqConstants.SECKILL_ORDER_DLQ).build();
    }

    @Bean
    public Binding seckillOrderBinding(Queue seckillOrderQueue, TopicExchange eventExchange) {
        return BindingBuilder.bind(seckillOrderQueue)
                .to(eventExchange)
                .with(MqConstants.SECKILL_ORDER_CREATE_KEY);
    }

    @Bean
    public Binding seckillOrderDlqBinding(Queue seckillOrderDlq, DirectExchange dlxExchange) {
        return BindingBuilder.bind(seckillOrderDlq)
                .to(dlxExchange)
                .with(MqConstants.DLQ_ROUTING_KEY);
    }
}
