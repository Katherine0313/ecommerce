package ecommerce.order.mq;

import ecommerce.order.ws.WebSocketSessionRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 后台推送消息发布器：先投 fanout 交换机，由各实例的监听器推本机连接。
 * <p>
 * MQ 关闭或投递异常时降级为只推本实例，保证单机部署、broker 故障时来单提醒仍然可用。
 */
@Slf4j
@Component
public class WsBroadcastPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final WebSocketSessionRegistry sessionRegistry;
    private final boolean fanoutEnabled;

    public WsBroadcastPublisher(RabbitTemplate rabbitTemplate,
                                WebSocketSessionRegistry sessionRegistry,
                                @Value("${mq.ws.fanout.enabled:true}") boolean fanoutEnabled) {
        this.rabbitTemplate = rabbitTemplate;
        this.sessionRegistry = sessionRegistry;
        this.fanoutEnabled = fanoutEnabled;
    }

    /** 广播一条 JSON 消息给所有实例上的后台连接 */
    public void broadcast(String json) {
        if (!fanoutEnabled) {
            sessionRegistry.broadcastLocal(json);
            return;
        }
        try {
            rabbitTemplate.convertAndSend(MqConstants.WS_BROADCAST_EXCHANGE, "", json);
        } catch (Exception e) {
            log.warn("WebSocket 广播投递 MQ 失败，降级本机推送: {}", e.getMessage());
            sessionRegistry.broadcastLocal(json);
        }
    }
}
