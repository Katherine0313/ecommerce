package ecommerce.order.mq;

import ecommerce.order.ws.WebSocketSessionRegistry;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 广播消息消费者：每个实例监听自己的匿名队列，只推本机 WebSocket 连接。
 */
@Component
@ConditionalOnProperty(name = "mq.ws.fanout.enabled", havingValue = "true", matchIfMissing = true)
public class WsBroadcastConsumer {

    private final WebSocketSessionRegistry sessionRegistry;

    public WsBroadcastConsumer(WebSocketSessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    @RabbitListener(queues = "#{wsBroadcastQueue.name}")
    public void onBroadcast(String payload) {
        sessionRegistry.broadcastLocal(payload);
    }
}
