package com.leonardo.order_api.excel;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Component
public class OrderExcelReader {

    public List<OrderImportRow> read(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new OrderImportException(List.of("File is required"));
        }

        List<OrderImportRow> rows = new ArrayList<>();

        try (InputStream inputStream = file.getInputStream();
             Workbook workbook = WorkbookFactory.create(inputStream)) {

            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();

            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);

                if (row == null || isBlankRow(row, formatter)) {
                    continue;
                }

                rows.add(new OrderImportRow(
                        rowIndex + 1,
                        cellValue(row, formatter, 0),
                        cellValue(row, formatter, 1),
                        cellValue(row, formatter, 2)
                ));
            }

            return rows;
        } catch (IOException exception) {
            throw new OrderImportException(List.of("Could not read Excel file"));
        }
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        return cellValue(row, formatter, 0).isBlank()
                && cellValue(row, formatter, 1).isBlank()
                && cellValue(row, formatter, 2).isBlank();
    }

    private String cellValue(Row row, DataFormatter formatter, int index) {
        return formatter.formatCellValue(row.getCell(index, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL)).trim();
    }
}
