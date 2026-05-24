package com.leonardo.order_api.controller;

import com.leonardo.order_api.exception.GlobalExceptionHandler;
import com.leonardo.order_api.exception.OrderValidationException;
import com.leonardo.order_api.excel.OrderImportResult;
import com.leonardo.order_api.service.OrderImportService;
import com.leonardo.order_api.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderControllerWebTest {

    private OrderService service;
    private OrderImportService importService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(OrderService.class);
        importService = mock(OrderImportService.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new OrderController(service, importService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnBadRequestWhenOrderPriceIsInvalid() throws Exception {
        when(service.createOrder(any())).thenThrow(new OrderValidationException("Price must be greater than zero"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customer": "Leonardo",
                                  "product": "Notebook",
                                  "price": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value("Price must be greater than zero"));
    }

    @Test
    void shouldKeepImportEndpointWorking() throws Exception {
        when(importService.importOrders(any())).thenReturn(new OrderImportResult(1, List.of()));

        mockMvc.perform(multipart("/orders/import")
                        .file("file", new byte[]{1, 2, 3}))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(1));
    }
}
