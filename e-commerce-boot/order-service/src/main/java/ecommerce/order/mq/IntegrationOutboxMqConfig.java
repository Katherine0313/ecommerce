package ecommerce.order.mq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ERP 订单集成事件拓扑，与秒杀事件完全隔离。
 * <p>
 * 秒杀继续使用 Spring Boot 自动配置的 {@code connectionFactory}（/ecommerce vhost）；
 * 订单集成使用独立 {@code integrationConnectionFactory} 连接 /erp vhost。
 * 两套连接共用同一 Broker 的地址与账号，只有 vhost 不同。
 */
@Configuration
@ConditionalOnProperty(name = "integration.outbox.enabled", havingValue = "true")
public class IntegrationOutboxMqConfig {

    static final String ORDER_EXCHANGE = "erp.integration.order";
    static final String ORDER_QUEUE = "erp.integration.order.q";
    static final String ORDER_ROUTING_KEY = "order.event";
    static final String ORDER_DLX = "erp.integration.order.dlx";
    static final String ORDER_DLQ = "erp.integration.order.dlq";

    /**
     * 订单集成专用 ConnectionFactory：地址/账号与秒杀一致，vhost 独立为 /erp。
     */
    @Bean
    public CachingConnectionFactory integrationConnectionFactory(
            @Value("${spring.rabbitmq.host:127.0.0.1}") String host,
            @Value("${spring.rabbitmq.port:5672}") int port,
            @Value("${spring.rabbitmq.username:ecommerce}") String username,
            @Value("${spring.rabbitmq.password:ecommerce}") String password,
            @Value("${integration.outbox.virtual-host:/erp}") String virtualHost) {
        CachingConnectionFactory cf = new CachingConnectionFactory(host, port);
        cf.setUsername(username);
        cf.setPassword(password);
        cf.setVirtualHost(virtualHost);
        return cf;
    }

    /**
     * 在 /erp vhost 声明拓扑；参数与 ERP 消费者侧一致，重复声明幂等。
     */
    @Bean
    public RabbitAdmin integrationRabbitAdmin(
            @Qualifier("integrationConnectionFactory") CachingConnectionFactory cf) {
        return new RabbitAdmin(cf);
    }

    @Bean
    public TopicExchange integrationOrderExchange() {
        return new TopicExchange(ORDER_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange integrationOrderDlx() {
        return new DirectExchange(ORDER_DLX, true, false);
    }

    @Bean
    public Queue integrationOrderQueue() {
        return QueueBuilder.durable(ORDER_QUEUE)
                .deadLetterExchange(ORDER_DLX)
                .deadLetterRoutingKey(ORDER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue integrationOrderDlq() {
        return QueueBuilder.durable(ORDER_DLQ).build();
    }

    @Bean
    public Binding integrationOrderBinding(
            @Qualifier("integrationOrderQueue") Queue queue,
            @Qualifier("integrationOrderExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(ORDER_ROUTING_KEY);
    }

    @Bean
    public Binding integrationOrderDlqBinding(
            @Qualifier("integrationOrderDlq") Queue dlq,
            @Qualifier("integrationOrderDlx") DirectExchange dlx) {
        return BindingBuilder.bind(dlq).to(dlx).with(ORDER_ROUTING_KEY);
    }
}
