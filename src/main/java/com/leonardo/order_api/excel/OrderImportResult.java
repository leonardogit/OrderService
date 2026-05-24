package com.leonardo.order_api.excel;

import java.util.List;

public record OrderImportResult(int importedCount, List<String> errors) {
}
