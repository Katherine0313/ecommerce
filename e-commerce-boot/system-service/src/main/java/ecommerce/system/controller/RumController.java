package ecommerce.system.controller;

import ecommerce.common.Result;
import ecommerce.system.service.RumMetricsRecorder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 前端 RUM 上报入口（免登录，前端 sendBeacon 调用）。
 * <p>
 * 只收聚合用的小字段，不做任何业务处理；超长、来源不符、限流超限一律静默 200，
 * 避免上报本身在浏览器控制台制造错误。
 */
@Tag(name = "监控-前端 RUM", description = "Web Vitals / JS 错误 / 慢接口上报")
@RestController
@RequestMapping("/api/monitor")
public class RumController {

    /** sendBeacon 单条上报上限 2KB */
    private static final long MAX_BODY_BYTES = 2048;

    private final RumMetricsRecorder recorder;
    private final Set<String> allowedOrigins;

    public RumController(RumMetricsRecorder recorder,
                         @Value("${monitor.rum.allowed-origins:https://www.xiaojiecpn.com,https://www.jiemids.com,https://api.jiemids.com}")
                         String allowedOrigins) {
        this.recorder = recorder;
        Set<String> origins = new HashSet<>();
        for (String origin : allowedOrigins.split(",")) {
            if (!origin.isBlank()) {
                origins.add(origin.trim());
            }
        }
        this.allowedOrigins = origins;
    }

    @Operation(summary = "前端 RUM 上报")
    @PostMapping("/rum")
    public Result<Void> report(@RequestBody(required = false) Map<String, Object> body,
                               HttpServletRequest request) {
        if (body == null || request.getContentLengthLong() > MAX_BODY_BYTES) {
            return Result.success();
        }
        String origin = request.getHeader("Origin");
        if (origin != null && !allowedOrigins.contains(origin)) {
            return Result.success();
        }
        recorder.record(body, clientIp(request));
        return Result.success();
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
