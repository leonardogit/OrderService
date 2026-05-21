package com.leonardo.order_api.controller;

import com.leonardo.order_api.entity.Order;
import com.leonardo.order_api.excel.OrderImportResult;
import com.leonardo.order_api.service.OrderImportService;
import com.leonardo.order_api.service.OrderService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService service;
    private final OrderImportService importService;

    public OrderController(OrderService service, OrderImportService importService) {
        this.service = service;
        this.importService = importService;
    }

    @PostMapping
    public Order createOrder(@RequestBody Order order) {
        return service.createOrder(order);
    }

    @GetMapping
    public List<Order> listOrders() {
        return service.listOrders();
    }

    @PostMapping("/import")
    public OrderImportResult importOrders(@RequestParam("file") MultipartFile file) {
        return importService.importOrders(file);
    }
}
