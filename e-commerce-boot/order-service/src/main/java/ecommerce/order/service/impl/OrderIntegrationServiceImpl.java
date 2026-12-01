package ecommerce.order.service.impl;

import ecommerce.exception.BusinessException;
import ecommerce.order.entity.Order;
import ecommerce.order.entity.OrderItem;
import ecommerce.order.mapper.OrderItemMapper;
import ecommerce.order.mapper.OrderMapper;
import ecommerce.order.service.OrderIntegrationService;
import ecommerce.order.vo.IntegrationOrderChangesVO;
import ecommerce.order.vo.IntegrationOrderDigestPageVO;
import ecommerce.order.vo.IntegrationOrderDigestVO;
import ecommerce.order.vo.IntegrationOrderItemVO;
import ecommerce.order.vo.IntegrationOrderVO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OrderIntegrationServiceImpl implements OrderIntegrationService {

    private static final int DEFAULT_LIMIT = 100;
    private static final int MAX_LIMIT = 200;

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;

    public OrderIntegrationServiceImpl(OrderMapper orderMapper, OrderItemMapper orderItemMapper) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
    }

    @Override
    public IntegrationOrderChangesVO listChanges(LocalDateTime updatedAfter, long afterId, int limit) {
        int size = limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        List<Order> queried = orderMapper.listIntegrationChanges(updatedAfter, afterId, size + 1);
        boolean hasMore = queried.size() > size;
        List<Order> orders = hasMore ? queried.subList(0, size) : queried;
        if (orders.isEmpty()) {
            return IntegrationOrderChangesVO.builder()
                    .list(List.of())
                    .nextUpdatedAt(updatedAfter)
                    .nextId(afterId)
                    .hasMore(false)
                    .build();
        }
        Order last = orders.get(orders.size() - 1);
        return IntegrationOrderChangesVO.builder()
                .list(assemble(orders))
                .nextUpdatedAt(last.getUpdatedAt())
                .nextId(last.getId())
                .hasMore(hasMore)
                .build();
    }

    @Override
    public IntegrationOrderDigestPageVO listCreatedBetween(LocalDateTime start, LocalDateTime end,
                                                           long afterId, int limit) {
        if (start == null || end == null || !start.isBefore(end)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "开始时间必须早于结束时间");
        }
        int size = limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        List<IntegrationOrderDigestVO> queried = orderMapper.listIntegrationDigests(start, end, afterId, size + 1);
        boolean hasMore = queried.size() > size;
        List<IntegrationOrderDigestVO> list = hasMore ? queried.subList(0, size) : queried;
        Long nextId = list.isEmpty() ? afterId : list.get(list.size() - 1).getId();
        return IntegrationOrderDigestPageVO.builder()
                .list(list)
                .nextId(nextId)
                .hasMore(hasMore)
                .build();
    }

    @Override
    public IntegrationOrderVO getByOrderNo(String orderNo) {
        Order order = orderMapper.findIntegrationByOrderNo(orderNo);
        if (order == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "订单不存在");
        }
        return assemble(List.of(order)).get(0);
    }

    private List<IntegrationOrderVO> assemble(List<Order> orders) {
        Map<Long, List<OrderItem>> itemsByOrder = orderItemMapper
                .listByOrderIds(orders.stream().map(Order::getId).toList()).stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId));
        return orders.stream()
                .map(order -> toVO(order, itemsByOrder.getOrDefault(order.getId(), List.of())))
                .toList();
    }

    private IntegrationOrderVO toVO(Order order, List<OrderItem> items) {
        return IntegrationOrderVO.builder()
                .id(order.getId())
                .orderNo(order.getOrderNo())
                .userId(order.getUserId())
                .payAmount(order.getPayAmount())
                .originalAmount(order.getOriginalAmount())
                .discountAmount(order.getDiscountAmount())
                .couponAmount(order.getCouponAmount())
                .payType(order.getPayType())
                .orderStatus(order.getOrderStatus())
                .remark(order.getRemark())
                .consignee(order.getConsignee())
                .phone(order.getPhone())
                .region(order.getRegion())
                .detailAddress(order.getDetailAddress())
                .createdAt(order.getCreatedAt())
                .payAt(order.getPayAt())
                .updatedAt(order.getUpdatedAt())
                .items(items.stream().map(this::toItemVO).toList())
                .build();
    }

    private IntegrationOrderItemVO toItemVO(OrderItem item) {
        return IntegrationOrderItemVO.builder()
                .id(item.getId())
                .productId(item.getProductId())
                .skuId(item.getSkuId())
                .skuCode(item.getSkuCode())
                .specJson(item.getSpecJson())
                .productName(item.getProductName())
                .salesPrice(item.getSalesPrice())
                .originalPrice(item.getOriginalPrice())
                .quantity(item.getQuantity())
                .subTotal(item.getSubTotal())
                .discountAmount(item.getDiscountAmount())
                .insuranceFee(item.getInsuranceFee())
                .afterSaleStatus(item.getAfterSaleStatus())
                .build();
    }
}
