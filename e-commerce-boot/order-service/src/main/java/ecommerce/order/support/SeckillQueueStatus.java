package ecommerce.order.support;

/**
 * 秒杀排队状态。
 */
public final class SeckillQueueStatus {

    /** 已入队，等待消费者落库 */
    public static final String QUEUED = "QUEUED";
    /** 下单成功（orderNo 可用） */
    public static final String SUCCESS = "SUCCESS";
    /** 下单失败（message 为原因） */
    public static final String FAILED = "FAILED";

    private SeckillQueueStatus() {
    }
}
