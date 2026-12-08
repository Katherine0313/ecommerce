package ecommerce.system.service;

import ecommerce.system.vo.ApiSyncResultVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动后自动从网关 OpenAPI 同步接口清单，避免每次部署后手工点「从 OpenAPI 同步」。
 * <p>
 * 放在后台线程里延迟执行：一是不阻塞服务启动，二是避开网关和其它服务尚未就绪的时间窗；
 * 失败只记日志并重试，不影响启动。
 */
@Slf4j
@Component
public class ApiDocAutoSyncRunner implements ApplicationRunner {

    private final ApiDocSyncService apiDocSyncService;
    private final boolean enabled;
    private final long initialDelayMs;
    private final long retryIntervalMs;
    private final int maxAttempts;

    public ApiDocAutoSyncRunner(ApiDocSyncService apiDocSyncService,
                                @Value("${system.api-doc.auto-sync.enabled:true}") boolean enabled,
                                @Value("${system.api-doc.auto-sync.initial-delay-ms:20000}") long initialDelayMs,
                                @Value("${system.api-doc.auto-sync.retry-interval-ms:15000}") long retryIntervalMs,
                                @Value("${system.api-doc.auto-sync.max-attempts:3}") int maxAttempts) {
        this.apiDocSyncService = apiDocSyncService;
        this.enabled = enabled;
        this.initialDelayMs = initialDelayMs;
        this.retryIntervalMs = retryIntervalMs;
        this.maxAttempts = maxAttempts;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.info("启动自动同步接口文档已关闭（system.api-doc.auto-sync.enabled=false）");
            return;
        }
        Thread thread = new Thread(this::syncWithRetry, "api-doc-auto-sync");
        thread.setDaemon(true);
        thread.start();
    }

    private void syncWithRetry() {
        sleep(initialDelayMs);
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                ApiSyncResultVO result = apiDocSyncService.sync();
                log.info("启动自动同步接口文档完成: 新增 {}，更新 {}，总计 {}，缺失 {}",
                        result.getAdded(), result.getUpdated(), result.getTotal(), result.getMissing());
                if (result.getErrors() != null && !result.getErrors().isEmpty()) {
                    log.warn("启动自动同步接口文档部分服务失败: {}", result.getErrors());
                }
                return;
            } catch (Exception e) {
                log.warn("启动自动同步接口文档失败（第 {}/{} 次）: {}", attempt, maxAttempts, e.getMessage());
                if (attempt < maxAttempts) {
                    sleep(retryIntervalMs);
                }
            }
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
