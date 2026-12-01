package ecommerce.order;

import ecommerce.order.entity.Order;
import ecommerce.order.entity.OrderItem;
import ecommerce.order.mapper.OrderItemMapper;
import ecommerce.order.mapper.OrderMapper;
import ecommerce.order.service.impl.OrderIntegrationServiceImpl;
import ecommerce.order.vo.IntegrationOrderChangesVO;
import ecommerce.order.vo.IntegrationOrderVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderIntegrationServiceImplTest {

    private static final LocalDateTime CURSOR_TIME = LocalDateTime.of(2026, 11, 30, 10, 0);

    @Mock
    private OrderMapper orderMapper;
    @Mock
    private OrderItemMapper orderItemMapper;
    @InjectMocks
    private OrderIntegrationServiceImpl service;

    @Test
    void advancesCursorToLastReturnedRowAndLoadsItemsInOneBatch() {
        List<Order> queried = List.of(
                order(8L, CURSOR_TIME), order(9L, CURSOR_TIME), order(10L, CURSOR_TIME.plusSeconds(1)));
        when(orderMapper.listIntegrationChanges(CURSOR_TIME, 7L, 3)).thenReturn(queried);
        OrderItem item = OrderItem.builder()
                .id(81L).orderId(8L).productId(100L).skuId(200L).skuCode("SKU-1")
                .specJson("{\"颜色\":\"黑\"}").productName("商品")
                .salesPrice(new BigDecimal("10.00")).originalPrice(new BigDecimal("12.00"))
                .quantity(2).subTotal(new BigDecimal("20.00"))
                .discountAmount(BigDecimal.ONE).insuranceFee(BigDecimal.ZERO).afterSaleStatus("none")
                .build();
        when(orderItemMapper.listByOrderIds(List.of(8L, 9L))).thenReturn(List.of(item));

        IntegrationOrderChangesVO result = service.listChanges(CURSOR_TIME, 7L, 2);

        assertEquals(2, result.getList().size());
        assertEquals(CURSOR_TIME, result.getNextUpdatedAt());
        assertEquals(9L, result.getNextId());
        assertTrue(result.getHasMore());
        assertEquals(81L, result.getList().get(0).getItems().get(0).getId());
        assertTrue(result.getList().get(1).getItems().isEmpty());
        verify(orderItemMapper).listByOrderIds(List.of(8L, 9L));
    }

    @Test
    void emptyBatchKeepsRequestCursorAndCapsLimit() {
        when(orderMapper.listIntegrationChanges(CURSOR_TIME, 42L, 201)).thenReturn(List.of());

        IntegrationOrderChangesVO result = service.listChanges(CURSOR_TIME, 42L, 500);

        assertTrue(result.getList().isEmpty());
        assertEquals(CURSOR_TIME, result.getNextUpdatedAt());
        assertEquals(42L, result.getNextId());
        assertFalse(result.getHasMore());
        verifyNoInteractions(orderItemMapper);
    }

    @Test
    void orderNoQueryUsesTheSameCompleteStructure() {
        Order order = order(8L, CURSOR_TIME);
        order.setOrderNo("ORD-8");
        order.setUserId(66L);
        order.setCreatedAt(CURSOR_TIME.minusDays(1));
        when(orderMapper.findIntegrationByOrderNo("ORD-8")).thenReturn(order);
        when(orderItemMapper.listByOrderIds(List.of(8L))).thenReturn(List.of(
                OrderItem.builder().id(81L).orderId(8L).productName("商品").build()));

        IntegrationOrderVO result = service.getByOrderNo("ORD-8");

        assertEquals("ORD-8", result.getOrderNo());
        assertEquals(66L, result.getUserId());
        assertEquals(CURSOR_TIME, result.getUpdatedAt());
        assertEquals("商品", result.getItems().get(0).getProductName());
        verify(orderItemMapper).listByOrderIds(List.of(8L));
    }

    private Order order(long id, LocalDateTime updatedAt) {
        return Order.builder().id(id).updatedAt(updatedAt).build();
    }
}
