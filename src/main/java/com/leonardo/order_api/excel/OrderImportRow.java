package com.leonardo.order_api.excel;

public record OrderImportRow(int line, String customer, String product, String price) {
}
