package ecommerce.order.mq;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 秒杀下单消息。
 * <p>
 * 只带消费方落库必需的最小字段：requestId 用于回写排队结果，eventId 用于消费幂等。
 *
 * @param eventId    消息唯一标识（消费端 SETNX 幂等键）
 * @param requestId  排队请求标识（前端轮询用）
 * @param couponId   秒杀券 ID
 * @param userId     下单用户 ID
 * @param occurredAt 消息产生时间
 */
public record SeckillOrderMessage(String eventId,
                                  String requestId,
                                  Long couponId,
                                  Long userId,
                                  // 全局序列化器输出 yyyy-MM-dd HH:mm:ss，反序列化必须显式指定同一格式，
                                  // 否则 Jackson 默认只认 ISO 的 T 分隔格式，消费端解析失败会一直排队
                                  @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime occurredAt) {
}
