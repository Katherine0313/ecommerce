package ecommerce.order.mq;

import ecommerce.cache.CacheKeys;
import ecommerce.cache.CacheTtl;
import ecommerce.exception.BusinessException;
import ecommerce.order.service.CouponSeckillService;
import ecommerce.order.support.SeckillQueueStatus;
import ecommerce.order.vo.SeckillOrderVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 秒杀下单消费者：异步创建订单并回写排队结果。
 * <p>
 * 幂等两层：eventId 的 SETNX 防重复投递；排队结果已是终态则直接跳过。
 * 业务失败（库存不足 / 重复购买）回补 Redis 预扣并标记 FAILED；
 * 非业务异常（DB 不可用等）直接抛出，交给本地重试与死信队列，避免误补偿造成超卖。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "seckill.async.enabled", havingValue = "true", matchIfMissing = true)
public class SeckillOrderConsumer {

    private final CouponSeckillService couponSeckillService;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    public SeckillOrderConsumer(CouponSeckillService couponSeckillService,
                                StringRedisTemplate stringRedisTemplate,
                                ObjectMapper objectMapper) {
        this.couponSeckillService = couponSeckillService;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = MqConstants.SECKILL_ORDER_QUEUE)
    public void onSeckillOrder(String payload) {
        SeckillOrderMessage message;
        try {
            message = objectMapper.readValue(payload, SeckillOrderMessage.class);
        } catch (Exception e) {
            // 报文本身坏了，重试也没用，直接进死信队列
            log.error("秒杀消息解析失败，丢弃并转死信：{}", payload, e);
            throw new IllegalArgumentException("秒杀消息格式错误", e);
        }

        String eventKey = CacheKeys.SECKILL_EVENT + message.eventId();
        Boolean first = stringRedisTemplate.opsForValue()
                .setIfAbsent(eventKey, "1", CacheTtl.SECKILL_RESULT);
        if (!Boolean.TRUE.equals(first)) {
            log.info("秒杀消息重复投递，跳过 eventId={}", message.eventId());
            return;
        }

        String status = couponSeckillService.getQueueStatus(message.requestId());
        if (SeckillQueueStatus.SUCCESS.equals(status) || SeckillQueueStatus.FAILED.equals(status)) {
            log.info("秒杀排队已是终态，跳过 requestId={}, status={}", message.requestId(), status);
            return;
        }

        try {
            SeckillOrderVO order = couponSeckillService.createOrderForUser(message.couponId(), message.userId());
            couponSeckillService.completeQueueResult(message.requestId(), message.userId(),
                    SeckillQueueStatus.SUCCESS, order.getOrderNo(), "下单成功");
            log.info("秒杀下单成功 requestId={}, orderNo={}", message.requestId(), order.getOrderNo());
        } catch (BusinessException e) {
            // 业务性失败：预扣的库存要还回去，否则少卖
            log.warn("秒杀下单失败 requestId={}, couponId={}, userId={}, 原因：{}",
                    message.requestId(), message.couponId(), message.userId(), e.getMessage());
            couponSeckillService.compensateSeckill(message.couponId(), message.userId());
            couponSeckillService.completeQueueResult(message.requestId(), message.userId(),
                    SeckillQueueStatus.FAILED, null, e.getMessage());
        }
    }
}
