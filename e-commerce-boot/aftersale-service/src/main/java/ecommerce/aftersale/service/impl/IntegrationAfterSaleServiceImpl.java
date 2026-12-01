package ecommerce.aftersale.service.impl;

import ecommerce.aftersale.dto.IntegrationAfterSaleRow;
import ecommerce.aftersale.entity.AfterSaleItem;
import ecommerce.aftersale.mapper.AfterSaleItemMapper;
import ecommerce.aftersale.mapper.IntegrationAfterSaleMapper;
import ecommerce.aftersale.service.IntegrationAfterSaleService;
import ecommerce.aftersale.vo.IntegrationAfterSaleItemVO;
import ecommerce.aftersale.vo.IntegrationAfterSalePageVO;
import ecommerce.aftersale.vo.IntegrationAfterSaleVO;
import ecommerce.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class IntegrationAfterSaleServiceImpl implements IntegrationAfterSaleService {

    private static final int DEFAULT_LIMIT = 100;
    private static final int MAX_LIMIT = 200;

    private final IntegrationAfterSaleMapper integrationAfterSaleMapper;
    private final AfterSaleItemMapper afterSaleItemMapper;

    public IntegrationAfterSaleServiceImpl(IntegrationAfterSaleMapper integrationAfterSaleMapper,
                                           AfterSaleItemMapper afterSaleItemMapper) {
        this.integrationAfterSaleMapper = integrationAfterSaleMapper;
        this.afterSaleItemMapper = afterSaleItemMapper;
    }

    @Override
    public IntegrationAfterSalePageVO list(String orderNo, LocalDateTime updatedAfter,
                                           long afterId, int limit) {
        int size = limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        String normalizedOrderNo = orderNo == null || orderNo.isBlank() ? null : orderNo.trim();
        List<IntegrationAfterSaleRow> rows = integrationAfterSaleMapper
                .listRefunded(normalizedOrderNo, updatedAfter, Math.max(afterId, 0), size);
        if (rows.isEmpty()) {
            return IntegrationAfterSalePageVO.builder()
                    .records(List.of())
                    .nextAfterId(afterId)
                    .build();
        }
        return IntegrationAfterSalePageVO.builder()
                .records(assemble(rows))
                .nextAfterId(rows.get(rows.size() - 1).getId())
                .build();
    }

    @Override
    public IntegrationAfterSaleVO getByAfterSaleNo(String afterSaleNo) {
        if (afterSaleNo == null || afterSaleNo.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "售后单号不能为空");
        }
        IntegrationAfterSaleRow row = integrationAfterSaleMapper
                .findRefundedByAfterSaleNo(afterSaleNo.trim());
        if (row == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "售后单不存在或未退款");
        }
        return assemble(List.of(row)).get(0);
    }

    private List<IntegrationAfterSaleVO> assemble(List<IntegrationAfterSaleRow> rows) {
        Map<Long, List<AfterSaleItem>> itemsBySale = afterSaleItemMapper
                .listByAfterSaleIds(rows.stream().map(IntegrationAfterSaleRow::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(AfterSaleItem::getAfterSaleId));
        return rows.stream()
                .map(row -> toVO(row, itemsBySale.getOrDefault(row.getId(), List.of())))
                .toList();
    }

    private IntegrationAfterSaleVO toVO(IntegrationAfterSaleRow row, List<AfterSaleItem> items) {
        return IntegrationAfterSaleVO.builder()
                .id(row.getId())
                .afterSaleNo(row.getAfterSaleNo())
                .refundNo(row.getRefundNo())
                .orderNo(row.getOrderNo())
                .orderId(row.getOrderId())
                .afterSaleType(row.getAfterSaleType())
                .status(row.getStatus())
                .refundAmount(row.getRefundAmount())
                .refundChannel(row.getRefundChannel())
                .refundedAt(row.getRefundedAt())
                .items(items.stream().map(this::toItemVO).toList())
                .build();
    }

    private IntegrationAfterSaleItemVO toItemVO(AfterSaleItem item) {
        return IntegrationAfterSaleItemVO.builder()
                .id(item.getId())
                .orderItemId(item.getOrderItemId())
                .productId(item.getProductId())
                .skuId(null)
                .quantity(item.getQuantity() == null
                        ? BigDecimal.ZERO : BigDecimal.valueOf(item.getQuantity()))
                .refundAmount(item.getRefundAmount())
                .insuranceFee(item.getInsuranceFee())
                .build();
    }
}
