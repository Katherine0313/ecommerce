package ecommerce.order.mq;

/**
 * 消息队列统一命名。
 * <p>
 * 命名规范见 docs/消息队列 第 2.2 节：业务交换机 topic、死信交换机 direct，
 * 队列 {域}.{事件}.queue，死信队列 {域}.{事件}.dlq。
 */
public final class MqConstants {

    /** 业务事件交换机（topic） */
    public static final String EVENT_EXCHANGE = "ecommerce.event";
    /** 死信交换机（direct） */
    public static final String DLX_EXCHANGE = "ecommerce.dlx";

    /** 秒杀下单队列 */
    public static final String SECKILL_ORDER_QUEUE = "seckill.order.queue";
    /** 秒杀下单死信队列 */
    public static final String SECKILL_ORDER_DLQ = "seckill.order.dlq";

    /** 秒杀下单 routing key */
    public static final String SECKILL_ORDER_CREATE_KEY = "seckill.order.create";
    /** 死信 routing key */
    public static final String DLQ_ROUTING_KEY = "seckill.order.dead";

    /** 后台管理端 WebSocket 广播交换机（fanout，每实例一个匿名队列） */
    public static final String WS_BROADCAST_EXCHANGE = "ws.broadcast";

    /** 待付款超时延迟队列：TTL 30 分钟，到期转 order.timeout */
    public static final String ORDER_UNPAID_DELAY_QUEUE = "order.unpaid.delay.30";
    /** 待付款超时处理队列 */
    public static final String ORDER_TIMEOUT_QUEUE = "order.timeout.queue";
    /** 待付款超时死信队列 */
    public static final String ORDER_TIMEOUT_DLQ = "order.timeout.dlq";

    /** 延迟队列投递 routing key */
    public static final String ORDER_UNPAID_DELAY_KEY = "order.unpaid.delay";
    /** 延迟到期关单 routing key */
    public static final String ORDER_TIMEOUT_KEY = "order.timeout";
    /** 超时关单死信 routing key */
    public static final String ORDER_TIMEOUT_DEAD_KEY = "order.timeout.dead";

    private MqConstants() {
    }
}
