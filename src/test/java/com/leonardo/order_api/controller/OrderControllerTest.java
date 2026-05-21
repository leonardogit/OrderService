package com.leonardo.order_api.controller;

import com.leonardo.order_api.entity.Order;
import com.leonardo.order_api.excel.OrderImportResult;
import com.leonardo.order_api.service.OrderImportService;
import com.leonardo.order_api.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderControllerTest {

    private OrderService service;
    private OrderImportService importService;
    private OrderController controller;

    @BeforeEach
    void setUp() {
        service = mock(OrderService.class);
        importService = mock(OrderImportService.class);
        controller = new OrderController(service, importService);
    }

    @Test
    void shouldCreateOrder() {
        Order order = new Order("Leonardo", "Notebook", 4500.00);
        when(service.createOrder(order)).thenReturn(order);

        Order result = controller.createOrder(order);

        assertEquals(order, result);
        verify(service).createOrder(order);
    }

    @Test
    void shouldListOrders() {
        List<Order> orders = List.of(new Order("Leonardo", "Notebook", 4500.00));
        when(service.listOrders()).thenReturn(orders);

        List<Order> result = controller.listOrders();

        assertEquals(orders, result);
        verify(service).listOrders();
    }

    @Test
    void shouldImportOrders() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "orders.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                new byte[]{1, 2, 3}
        );
        OrderImportResult importResult = new OrderImportResult(2, List.of());
        when(importService.importOrders(file)).thenReturn(importResult);

        OrderImportResult result = controller.importOrders(file);

        assertEquals(importResult, result);
        verify(importService).importOrders(file);
    }
}
