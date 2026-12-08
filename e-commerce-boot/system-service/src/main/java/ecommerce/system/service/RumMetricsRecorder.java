package ecommerce.system.service;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 前端 RUM 上报 → Micrometer 指标。
 * <p>
 * 只保留低基数标签（页面枚举 / 指标名枚举 / 接口分组 / 错误类型），
 * 错误文案、URL 参数、用户信息一律不入标签，避免时序爆炸。
 * 指标随 system-service 的 /actuator/prometheus 暴露，Prometheus 无需改抓取配置。
 */
@Slf4j
@Component
public class RumMetricsRecorder {

    /** 页面白名单：前端只上报这些值，其余落 other */
    private static final Set<String> PAGES = Set.of(
            "mall-home", "mall-category", "mall-detail", "mall-search", "mall-cart",
            "mall-order", "mall-pay", "mall-user", "mall-other",
            "admin-dashboard", "admin-order", "admin-product", "admin-user", "admin-system", "admin-other",
            "other");
    /** Web Vitals 指标名（CLS 无量纲，单独用 Summary） */
    private static final Set<String> TIMED_VITALS = Set.of("LCP", "INP", "FCP", "TTFB");
    /** 接口分组白名单：取 /api/ 后的第一段，未知的归 other */
    private static final Set<String> API_GROUPS = Set.of(
            "products", "categories", "home", "tags", "banners", "articles", "reviews",
            "orders", "cart", "address", "coupons", "after-sales", "user", "agent", "monitor", "other");

    private static final int RATE_LIMIT_PER_MINUTE = 60;

    private final MeterRegistry meterRegistry;
    private final StringRedisTemplate stringRedisTemplate;
    private final Map<String, Timer> vitalTimers = new ConcurrentHashMap<>();

    public RumMetricsRecorder(MeterRegistry meterRegistry, StringRedisTemplate stringRedisTemplate) {
        this.meterRegistry = meterRegistry;
        this.stringRedisTemplate = stringRedisTemplate;
        // 预注册常用页面，保证没有前端流量时面板显示 0 而不是 No data
        for (String page : List.of("mall-home", "mall-detail", "mall-cart", "mall-order", "admin-dashboard", "other")) {
            for (String type : List.of("error", "rejection")) {
                meterRegistry.counter("frontend.web.js.error", "page", page, "type", type);
            }
        }
        for (String group : List.of("products", "orders", "user", "admin", "other")) {
            for (String reason : List.of("slow", "5xx")) {
                meterRegistry.counter("frontend.web.api.slow", "api_group", group, "reason", reason);
            }
        }
    }

    /**
     * 记录一条上报。非法/超限的数据静默丢弃，绝不因为监控影响页面。
     */
    public void record(Map<String, Object> body, String clientIp) {
        if (!allow(clientIp)) {
            return;
        }
        String type = string(body.get("type"));
        String page = page(body.get("page"));
        try {
            switch (type == null ? "" : type) {
                case "vital" -> recordVital(page, body);
                case "error" -> recordError(page, body);
                case "api" -> recordApi(page, body);
                default -> { }
            }
        } catch (RuntimeException e) {
            log.debug("RUM 上报解析失败: {}", e.getMessage());
        }
    }

    private void recordVital(String page, Map<String, Object> body) {
        String name = string(body.get("name"));
        double value = number(body.get("value"));
        if (name == null || value <= 0 || value > 600_000) {
            return;
        }
        if ("CLS".equals(name)) {
            DistributionSummary.builder("frontend.web.cls")
                    .tag("page", page)
                    .publishPercentileHistogram()
                    .register(meterRegistry)
                    .record(value);
            return;
        }
        if (!TIMED_VITALS.contains(name)) {
            return;
        }
        vitalTimers.computeIfAbsent(page + "|" + name, k -> Timer.builder("frontend.web.vital")
                        .tag("metric", name)
                        .tag("page", page)
                        .publishPercentileHistogram()
                        .register(meterRegistry))
                .record(Duration.ofMillis(Math.round(value)));
    }

    private void recordError(String page, Map<String, Object> body) {
        String type = "rejection".equals(string(body.get("kind"))) ? "rejection" : "error";
        meterRegistry.counter("frontend.web.js.error", "page", page, "type", type).increment();
    }

    private void recordApi(String page, Map<String, Object> body) {
        Integer status = integer(body.get("status"));
        double ms = number(body.get("ms"));
        boolean error = status != null && status >= 500;
        if (!error && ms <= 1000) {
            return;
        }
        String group = apiGroup(string(body.get("api")));
        meterRegistry.counter("frontend.web.api.slow", "api_group", group, "reason", error ? "5xx" : "slow")
                .increment();
    }

    private String apiGroup(String api) {
        if (api == null) {
            return "other";
        }
        String trimmed = api.startsWith("/") ? api.substring(1) : api;
        if (trimmed.startsWith("api/")) {
            trimmed = trimmed.substring(4);
        }
        int slash = trimmed.indexOf('/');
        String group = slash > 0 ? trimmed.substring(0, slash) : trimmed;
        if ("admin".equals(group)) {
            return "admin";
        }
        return API_GROUPS.contains(group) ? group : "other";
    }

    private String page(Object raw) {
        String page = string(raw);
        return page != null && PAGES.contains(page) ? page : "other";
    }

    private boolean allow(String clientIp) {
        if (clientIp == null) {
            return true;
        }
        try {
            String key = "monitor:rum:rate:" + clientIp;
            Long count = stringRedisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                stringRedisTemplate.expire(key, Duration.ofMinutes(1));
            }
            return count == null || count <= RATE_LIMIT_PER_MINUTE;
        } catch (RuntimeException e) {
            // Redis 故障时放行，监控不能反过来影响页面
            return true;
        }
    }

    private static String string(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static double number(Object v) {
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return v == null ? 0 : Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static Integer integer(Object v) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return v == null ? null : Integer.valueOf(String.valueOf(v));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
