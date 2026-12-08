package ecommerce.system.service;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 慢 SQL 指标采集：每分钟统计近 5 分钟的慢 SQL 条数与最大耗时，写入 Micrometer。
 * <p>
 * 慢 SQL 明细由 common 的 SQL 拦截器写入 admin_db_slow_sql，这里只做聚合，
 * 指标随 /actuator/prometheus 暴露，供 Grafana 面板与告警使用。
 */
@Slf4j
@Component
public class SlowSqlMetricsJob {

    private static final String WINDOW_SQL =
            "SELECT COUNT(*), COALESCE(MAX(cost_ms), 0) FROM admin_db_slow_sql "
                    + "WHERE created_at >= DATE_SUB(NOW(), INTERVAL 5 MINUTE)";

    @Resource
    private JdbcTemplate jdbcTemplate;
    @Resource
    private MeterRegistry meterRegistry;

    private final AtomicLong count5m = new AtomicLong();
    private final AtomicLong maxCostMs = new AtomicLong();

    @PostConstruct
    void init() {
        Gauge.builder("ecommerce.slow.sql.count", count5m, AtomicLong::get)
                .tag("window", "5m")
                .description("近 5 分钟慢 SQL 条数")
                .register(meterRegistry);
        Gauge.builder("ecommerce.slow.sql.max.cost.ms", maxCostMs, AtomicLong::get)
                .tag("window", "5m")
                .description("近 5 分钟慢 SQL 最大耗时（毫秒）")
                .register(meterRegistry);
    }

    @Scheduled(initialDelay = 30_000, fixedDelay = 60_000)
    public void collect() {
        try {
            jdbcTemplate.query(WINDOW_SQL, rs -> {
                if (rs.next()) {
                    count5m.set(rs.getLong(1));
                    maxCostMs.set(rs.getLong(2));
                }
                return null;
            });
        } catch (RuntimeException e) {
            // 表不存在或数据库短暂不可用都不应影响 system-service 本身
            log.warn("慢 SQL 指标采集失败: {}", e.getMessage());
        }
    }
}
