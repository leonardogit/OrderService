package com.leonardo.order_api.excel;

import java.util.List;

public class OrderImportException extends RuntimeException {

    private final List<String> errors;

    public OrderImportException(List<String> errors) {
        super(String.join("; ", errors));
        this.errors = errors;
    }

    public List<String> getErrors() {
        return errors;
    }
}
