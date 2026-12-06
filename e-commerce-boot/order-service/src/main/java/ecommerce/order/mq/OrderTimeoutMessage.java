package ecommerce.order.mq;

/**
 * 待付款超时关单消息。
 *
 * @param orderId 订单 ID（消费端按它二次确认状态后关单）
 * @param orderNo 订单号（仅用于日志排查）
 */
public record OrderTimeoutMessage(Long orderId, String orderNo) {
}
