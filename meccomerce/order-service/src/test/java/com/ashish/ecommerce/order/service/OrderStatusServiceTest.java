package com.ashish.ecommerce.order.service;

import com.ashish.ecommerce.order.dto.OrderResponse;
import com.ashish.ecommerce.order.dto.UpdateOrderStatusRequest;
import com.ashish.ecommerce.order.entity.Order;
import com.ashish.ecommerce.order.entity.OrderStatus;
import com.ashish.ecommerce.order.entity.OrderStatusHistory;
import com.ashish.ecommerce.order.messaging.OrderEventPublisher;
import com.ashish.ecommerce.order.repository.OrderRepository;
import com.ashish.ecommerce.order.repository.OrderStatusHistoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderStatusServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderStatusHistoryRepository statusHistoryRepository;
    @Mock
    private OrderEventPublisher eventPublisher;
    @Mock
    private OrderService orderService;

    @InjectMocks
    private OrderStatusService orderStatusService;

    @Test
    void adminCanMarkPendingOrderDeliveredDirectly() {
        Order order = Order.builder()
                .id(1L)
                .orderNumber("ORD-1001")
                .status(OrderStatus.PENDING)
                .build();

        OrderResponse expected = OrderResponse.builder()
                .id(1L)
                .status(OrderStatus.DELIVERED)
                .build();

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderService.getOrderById(1L, null, true)).thenReturn(expected);

        OrderResponse result = orderStatusService.updateOrderStatus(
                1L,
                UpdateOrderStatusRequest.builder().status(OrderStatus.DELIVERED).build(),
                "admin@trendora.com"
        );

        assertEquals(OrderStatus.DELIVERED, result.getStatus());
        verify(statusHistoryRepository).save(any(OrderStatusHistory.class));
        verify(eventPublisher).publishOrderDelivered(order);
    }

    @Test
    void adminCanTransitionConfirmedOrderToProcessingOrShipped() {
        Order order = Order.builder()
                .id(2L)
                .orderNumber("ORD-1002")
                .status(OrderStatus.CONFIRMED)
                .build();

        OrderResponse expected = OrderResponse.builder()
                .id(2L)
                .status(OrderStatus.SHIPPED)
                .build();

        when(orderRepository.findById(2L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderService.getOrderById(2L, null, true)).thenReturn(expected);

        OrderResponse result = orderStatusService.updateOrderStatus(
                2L,
                UpdateOrderStatusRequest.builder().status(OrderStatus.SHIPPED).build(),
                "admin@trendora.com"
        );

        assertEquals(OrderStatus.SHIPPED, result.getStatus());
        verify(eventPublisher).publishOrderShipped(order);
    }
}

