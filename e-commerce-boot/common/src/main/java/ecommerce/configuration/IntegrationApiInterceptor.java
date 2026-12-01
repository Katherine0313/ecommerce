package ecommerce.configuration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * ERP 集成接口（/api/integration/**）共享密钥鉴权，独立于用户 JWT 与权限体系。
 */
@Slf4j
@Component
public class IntegrationApiInterceptor implements HandlerInterceptor {

    private static final String TOKEN_HEADER = "X-Integration-Token";

    private final String integrationToken;

    public IntegrationApiInterceptor(@Value("${integration.order.token:}") String integrationToken) {
        this.integrationToken = integrationToken == null ? "" : integrationToken.trim();
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (integrationToken.isEmpty()) {
            log.error("订单集成接口未配置共享密钥（integration.order.token / 环境变量 ORDER_INTEGRATION_TOKEN）: uri={}",
                    request.getRequestURI());
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "integration token not configured");
            return false;
        }
        if (integrationToken.equals(request.getHeader(TOKEN_HEADER))) {
            return true;
        }
        log.warn("订单集成接口鉴权失败: uri={}", request.getRequestURI());
        writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "forbidden");
        return false;
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"data\":null,\"message\":\"" + message
                + "\",\"code\":null}");
    }
}
