package ecommerce.order.mq;

import org.springframework.amqp.core.AnonymousQueue;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 后台来单提醒的跨实例广播拓扑。
 * <p>
 * fanout 交换机 + 每实例一个匿名队列：A 实例推送的消息，B/C 实例也能收到并推给各自本机的后台连接。
 * 匿名队列随连接断开自动删除，实例扩容/缩容不需要运维介入。
 */
@Configuration
@ConditionalOnProperty(name = "mq.ws.fanout.enabled", havingValue = "true", matchIfMissing = true)
public class WsBroadcastMqConfig {

    @Bean
    public FanoutExchange wsBroadcastExchange() {
        return new FanoutExchange(MqConstants.WS_BROADCAST_EXCHANGE, true, false);
    }

    @Bean
    public Queue wsBroadcastQueue() {
        return new AnonymousQueue();
    }

    @Bean
    public Binding wsBroadcastBinding(Queue wsBroadcastQueue, FanoutExchange wsBroadcastExchange) {
        return BindingBuilder.bind(wsBroadcastQueue).to(wsBroadcastExchange);
    }
}
