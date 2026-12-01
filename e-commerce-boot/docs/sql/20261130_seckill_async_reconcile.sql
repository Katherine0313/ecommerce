-- 秒杀异步化：注册库存对账动态任务（每 10 分钟执行一次）
-- 异步扣库存后 Redis 与 DB 可能因补偿失败而不一致，对账是唯一的兜底手段。
INSERT INTO `admin_monitor_task`
  (`task_name`, `task_group`, `bean_name`, `method_name`, `task_type`, `schedule_value`, `status`, `concurrent`, `remark`)
VALUES
  ('reconcileSeckillStock', 'order-service', 'reconcileSeckillStockTaskRunner',
   'run', 2, '600000', 1, 1, '秒杀库存对账：Redis 预扣与 DB 不一致时以 DB 为准')
ON DUPLICATE KEY UPDATE
  `task_group` = VALUES(`task_group`), `bean_name` = VALUES(`bean_name`), `method_name` = VALUES(`method_name`),
  `task_type` = VALUES(`task_type`), `schedule_value` = VALUES(`schedule_value`), `status` = VALUES(`status`),
  `concurrent` = VALUES(`concurrent`), `remark` = VALUES(`remark`), `update_time` = NOW();

SELECT id, task_name, task_group, schedule_value, status, concurrent
FROM `admin_monitor_task`
WHERE task_name = 'reconcileSeckillStock';
