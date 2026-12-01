package ecommerce.order.controller;

import ecommerce.common.Result;
import ecommerce.order.service.OrderIntegrationService;
import ecommerce.order.vo.IntegrationOrderChangesVO;
import ecommerce.order.vo.IntegrationOrderDigestPageVO;
import ecommerce.order.vo.IntegrationOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/** ERP 订单集成接口，由 X-Integration-Token 独立鉴权。 */
@Tag(name = "ERP 订单集成", description = "独立共享密钥鉴权，不使用用户 JWT")
@RestController
@RequestMapping("/api/integration/orders")
public class OrderIntegrationController {

    private final OrderIntegrationService orderIntegrationService;

    public OrderIntegrationController(OrderIntegrationService orderIntegrationService) {
        this.orderIntegrationService = orderIntegrationService;
    }

    @Operation(summary = "按 updatedAt + id 游标增量查询订单")
    @GetMapping("/changes")
    public Result<IntegrationOrderChangesVO> listChanges(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime updatedAfter,
            @RequestParam(defaultValue = "0") long afterId,
            @RequestParam(defaultValue = "100") int limit) {
        return Result.success(orderIntegrationService.listChanges(updatedAfter, afterId, limit));
    }

    @Operation(summary = "按创建日期范围分页查询订单摘要（对账用）")
    @GetMapping("/by-created-at")
    public Result<IntegrationOrderDigestPageVO> listCreatedBetween(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(defaultValue = "0") long afterId,
            @RequestParam(defaultValue = "100") int limit) {
        return Result.success(orderIntegrationService.listCreatedBetween(start, end, afterId, limit));
    }

    @Operation(summary = "按外部订单号查询完整订单")
    @GetMapping("/{orderNo}")
    public Result<IntegrationOrderVO> getByOrderNo(@PathVariable String orderNo) {
        return Result.success(orderIntegrationService.getByOrderNo(orderNo));
    }
}
