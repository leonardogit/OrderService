package com.leonardo.order_api.service;

import com.leonardo.order_api.entity.Order;
import com.leonardo.order_api.excel.OrderExcelReader;
import com.leonardo.order_api.excel.OrderImportException;
import com.leonardo.order_api.excel.OrderImportResult;
import com.leonardo.order_api.excel.OrderImportRow;
import com.leonardo.order_api.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderImportServiceTest {

    private OrderRepository repository;
    private OrderExcelReader excelReader;
    private OrderImportService service;

    @BeforeEach
    void setUp() {
        repository = mock(OrderRepository.class);
        excelReader = mock(OrderExcelReader.class);
        service = new OrderImportService(repository, excelReader);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldImportOrdersFromRowsReadFromExcelFile() {
        MockMultipartFile file = new MockMultipartFile("file", new byte[]{1, 2, 3});
        when(excelReader.read(file)).thenReturn(List.of(
                new OrderImportRow(2, "Leonardo", "Notebook", "4500.00"),
                new OrderImportRow(3, "Maria", "Mouse", "120.50")
        ));

        OrderImportResult result = service.importOrders(file);

        assertEquals(2, result.importedCount());
        ArgumentCaptor<Iterable<Order>> ordersCaptor = ArgumentCaptor.forClass(Iterable.class);
        verify(repository).saveAll(ordersCaptor.capture());

        List<Order> savedOrders = StreamSupport.stream(ordersCaptor.getValue().spliterator(), false).toList();
        assertEquals("Leonardo", savedOrders.get(0).getCustomer());
        assertEquals("Notebook", savedOrders.get(0).getProduct());
        assertEquals(4500.00, savedOrders.get(0).getPrice());
        assertEquals("Maria", savedOrders.get(1).getCustomer());
        assertEquals("Mouse", savedOrders.get(1).getProduct());
        assertEquals(120.50, savedOrders.get(1).getPrice());
    }

    @Test
    void shouldRejectInvalidRowsAndNotSaveAnyOrder() {
        MockMultipartFile file = new MockMultipartFile("file", new byte[]{1, 2, 3});
        when(excelReader.read(file)).thenReturn(List.of(
                new OrderImportRow(2, "", "Notebook", "4500.00"),
                new OrderImportRow(3, "Maria", "Mouse", "0")
        ));

        OrderImportException exception = assertThrows(
                OrderImportException.class,
                () -> service.importOrders(file)
        );

        assertEquals(List.of(
                "Line 2: customer is required",
                "Line 3: price must be greater than zero"
        ), exception.getErrors());
        verify(repository, never()).saveAll(anyList());
    }

    @Test
    void shouldRejectRowsWithMissingProductAndInvalidPriceFormats() {
        MockMultipartFile file = new MockMultipartFile("file", new byte[]{1, 2, 3});
        when(excelReader.read(file)).thenReturn(List.of(
                new OrderImportRow(2, "Leonardo", "", ""),
                new OrderImportRow(3, "Maria", "Mouse", "invalid")
        ));

        OrderImportException exception = assertThrows(
                OrderImportException.class,
                () -> service.importOrders(file)
        );

        assertEquals(List.of(
                "Line 2: product is required",
                "Line 2: price is required",
                "Line 3: price must be a number"
        ), exception.getErrors());
        verify(repository, never()).saveAll(anyList());
    }

    @Test
    void shouldRejectFileWithoutOrders() {
        MockMultipartFile file = new MockMultipartFile("file", new byte[]{1, 2, 3});
        when(excelReader.read(file)).thenReturn(List.of());

        OrderImportException exception = assertThrows(
                OrderImportException.class,
                () -> service.importOrders(file)
        );

        assertEquals(List.of("File does not contain orders"), exception.getErrors());
        verify(repository, never()).saveAll(anyList());
    }

    @Test
    void shouldPropagateReaderValidationErrors() {
        MockMultipartFile file = new MockMultipartFile("file", new byte[0]);
        when(excelReader.read(file)).thenThrow(new OrderImportException(List.of("File is required")));

        OrderImportException exception = assertThrows(
                OrderImportException.class,
                () -> service.importOrders(file)
        );

        assertEquals(List.of("File is required"), exception.getErrors());
        verify(repository, never()).saveAll(any());
    }
}
