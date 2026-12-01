package ecommerce.order.service;

import ecommerce.common.PageVO;
import ecommerce.order.dto.SeckillRefundApplyDTO;
import ecommerce.order.vo.SeckillCouponVO;
import ecommerce.order.vo.SeckillOrderVO;
import ecommerce.order.vo.SeckillQueueResultVO;
import ecommerce.order.vo.SeckillQueueVO;

/**
 * C 端优惠券秒杀 Service。
 */
public interface CouponSeckillService {

    /** 秒杀券列表（分页） */
    PageVO<SeckillCouponVO> list(int page, int pageSize);

    /** 秒杀券详情 */
    SeckillCouponVO detail(Long couponId);

    /** 发起秒杀：异步链路返回 QUEUED + requestId，同步链路直接返回订单号 */
    SeckillQueueVO createOrder(Long couponId);

    /** 给指定用户创建待支付订单（MQ 消费者调用，含库存乐观锁重试） */
    SeckillOrderVO createOrderForUser(Long couponId, Long userId);

    /** 轮询排队结果 */
    SeckillQueueResultVO queryQueueResult(String requestId);

    /** 排队状态；记录不存在返回 null */
    String getQueueStatus(String requestId);

    /** 回写排队结果（消费者 / 生产端失败时调用） */
    void completeQueueResult(String requestId, Long userId, String status, String orderNo, String message);

    /** 回补 Redis 预扣库存并移除已购标记（key 不存在时不动） */
    void compensateSeckill(Long couponId, Long userId);

    /** 对账：以 DB 为准修正 Redis 库存，返回修正的券数量（定时任务调用） */
    int reconcile();

    /** 查询自己的订单 */
    SeckillOrderVO getOrder(String orderNo);

    /** 我的秒杀订单列表（分页，status 为 null 时返回全部） */
    PageVO<SeckillOrderVO> myOrders(int page, int pageSize, Integer status);

    /** 取消待支付订单并回补库存 */
    void cancel(String orderNo);

    /** 模拟支付：发券并置为已支付 */
    SeckillOrderVO pay(String orderNo, String payType);

    /** 申请退款（仅未使用的券） */
    void applyRefund(String orderNo, SeckillRefundApplyDTO dto);

    /** 关闭超时未支付订单，返回处理条数 */
    int closeExpired();
}
