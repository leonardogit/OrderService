package com.leonardo.order_api.excel;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderExcelReaderTest {

    private OrderExcelReader reader;

    @BeforeEach
    void setUp() {
        reader = new OrderExcelReader();
    }

    @Test
    void shouldReadRowsFromExcelFileAndIgnoreBlankRows() throws IOException {
        MockMultipartFile file = excelFile(List.of(
                List.of("", "", ""),
                List.of("Leonardo", "Notebook", "4500.00"),
                List.of("Maria", "Mouse", "120.50")
        ));

        List<OrderImportRow> rows = reader.read(file);

        assertEquals(2, rows.size());
        assertEquals(new OrderImportRow(3, "Leonardo", "Notebook", "4500.00"), rows.get(0));
        assertEquals(new OrderImportRow(4, "Maria", "Mouse", "120.50"), rows.get(1));
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", new byte[0]);

        OrderImportException exception = assertThrows(
                OrderImportException.class,
                () -> reader.read(file)
        );

        assertEquals(List.of("File is required"), exception.getErrors());
    }

    @Test
    void shouldMapImportExceptionToBadRequestBody() {
        OrderImportExceptionHandler handler = new OrderImportExceptionHandler();
        OrderImportException exception = new OrderImportException(List.of("Line 2: customer is required"));

        OrderImportResult result = handler.handleOrderImportException(exception);

        assertEquals(0, result.importedCount());
        assertEquals(List.of("Line 2: customer is required"), result.errors());
    }

    private MockMultipartFile excelFile(List<List<String>> rows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("orders");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("customer");
            header.createCell(1).setCellValue("product");
            header.createCell(2).setCellValue("price");

            for (int index = 0; index < rows.size(); index++) {
                Row row = sheet.createRow(index + 1);
                List<String> values = rows.get(index);
                row.createCell(0).setCellValue(values.get(0));
                row.createCell(1).setCellValue(values.get(1));
                row.createCell(2).setCellValue(values.get(2));
            }

            workbook.write(outputStream);

            return new MockMultipartFile(
                    "file",
                    "orders.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    outputStream.toByteArray()
            );
        }
    }
}
