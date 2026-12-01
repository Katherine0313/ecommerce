package ecommerce.order.service;

import ecommerce.task.MonitoredTaskRunner;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 秒杀库存对账：以 DB 为准修正 Redis 预扣库存。
 * <p>
 * 手动执行入口；定时触发由 admin_monitor_task 动态调度（见 docs/sql/20261130_seckill_async_reconcile.sql）。
 */
@Slf4j
@Component
public class ReconcileSeckillStockTaskRunner implements MonitoredTaskRunner {

    @Resource
    private CouponSeckillService couponSeckillService;

    @Override
    public String taskName() {
        return "reconcileSeckillStock";
    }

    @Override
    public void run() {
        int corrected = couponSeckillService.reconcile();
        if (corrected > 0) {
            log.warn("秒杀库存对账完成，修正 {} 个券的 Redis 库存", corrected);
        }
    }
}
