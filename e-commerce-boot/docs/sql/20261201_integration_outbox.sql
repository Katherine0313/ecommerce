-- ERP 订单集成 Outbox：支付、取消、退款事件与业务更新在同一本地事务落表。
-- 2026-12-01
-- 兼容 MySQL 5.7；脚本需按库手工执行，应用不会自动执行。

CREATE TABLE IF NOT EXISTS `integration_outbox` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `event_id` char(36) NOT NULL COMMENT '事件 UUID',
  `event_type` varchar(32) NOT NULL COMMENT 'ORDER_PAID / ORDER_CANCELLED / ORDER_REFUNDED',
  `aggregate_id` varchar(64) NOT NULL COMMENT '订单号',
  `order_status` int DEFAULT NULL COMMENT '事件发生时的订单状态',
  `payload` varchar(2000) NOT NULL COMMENT '完整事件 JSON',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / SENT / FAILED',
  `retry_count` int NOT NULL DEFAULT 0,
  `next_retry_time` datetime DEFAULT NULL,
  `last_error` varchar(1000) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_id` (`event_id`),
  KEY `idx_status_retry` (`status`, `next_retry_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ERP 订单集成事件 Outbox';
