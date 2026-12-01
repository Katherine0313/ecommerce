package ecommerce.aftersale.controller;

import ecommerce.aftersale.service.IntegrationAfterSaleService;
import ecommerce.aftersale.vo.IntegrationAfterSalePageVO;
import ecommerce.aftersale.vo.IntegrationAfterSaleVO;
import ecommerce.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/** ERP 售后集成接口，由 X-Integration-Token 独立鉴权。 */
@Tag(name = "ERP 售后集成", description = "独立共享密钥鉴权，不使用用户 JWT")
@RestController
@RequestMapping("/api/integration/aftersales")
public class IntegrationAfterSaleController {

    private final IntegrationAfterSaleService integrationAfterSaleService;

    public IntegrationAfterSaleController(IntegrationAfterSaleService integrationAfterSaleService) {
        this.integrationAfterSaleService = integrationAfterSaleService;
    }

    @Operation(summary = "按订单号/更新时间游标查询已退款售后单")
    @GetMapping
    public Result<IntegrationAfterSalePageVO> list(
            @RequestParam(required = false) String orderNo,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime updatedAfter,
            @RequestParam(defaultValue = "0") long afterId,
            @RequestParam(defaultValue = "100") int limit) {
        return Result.success(integrationAfterSaleService.list(orderNo, updatedAfter, afterId, limit));
    }

    @Operation(summary = "按售后单号查询已退款售后单")
    @GetMapping("/{afterSaleNo}")
    public Result<IntegrationAfterSaleVO> detail(@PathVariable String afterSaleNo) {
        return Result.success(integrationAfterSaleService.getByAfterSaleNo(afterSaleNo));
    }
}
