package com.leonardo.order_api.service;

import com.leonardo.order_api.entity.Order;
import com.leonardo.order_api.excel.OrderExcelReader;
import com.leonardo.order_api.excel.OrderImportException;
import com.leonardo.order_api.excel.OrderImportResult;
import com.leonardo.order_api.excel.OrderImportRow;
import com.leonardo.order_api.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Service
public class OrderImportService {

    private final OrderRepository repository;
    private final OrderExcelReader excelReader;

    public OrderImportService(OrderRepository repository, OrderExcelReader excelReader) {
        this.repository = repository;
        this.excelReader = excelReader;
    }

    public OrderImportResult importOrders(MultipartFile file) {
        List<OrderImportRow> rows = excelReader.read(file);
        List<Order> orders = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (OrderImportRow row : rows) {
            parseRow(row, orders, errors);
        }

        if (orders.isEmpty() && errors.isEmpty()) {
            errors.add("File does not contain orders");
        }

        if (!errors.isEmpty()) {
            throw new OrderImportException(errors);
        }

        repository.saveAll(orders);

        return new OrderImportResult(orders.size(), List.of());
    }

    private void parseRow(OrderImportRow row, List<Order> orders, List<String> errors) {
        if (row.customer().isBlank()) {
            errors.add("Line " + row.line() + ": customer is required");
        }

        if (row.product().isBlank()) {
            errors.add("Line " + row.line() + ": product is required");
        }

        Double price = parsePrice(row.price(), row.line(), errors);

        if (!row.customer().isBlank() && !row.product().isBlank() && price != null) {
            orders.add(new Order(row.customer(), row.product(), price));
        }
    }

    private Double parsePrice(String value, int line, List<String> errors) {
        if (value.isBlank()) {
            errors.add("Line " + line + ": price is required");
            return null;
        }

        try {
            double price = Double.parseDouble(value.replace(",", "."));

            if (price <= 0) {
                errors.add("Line " + line + ": price must be greater than zero");
                return null;
            }

            return price;
        } catch (NumberFormatException exception) {
            errors.add("Line " + line + ": price must be a number");
            return null;
        }
    }
}
