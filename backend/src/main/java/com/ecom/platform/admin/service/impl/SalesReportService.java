package com.ecom.platform.admin.service.impl;

import com.ecom.platform.order.entity.Order;
import com.ecom.platform.order.entity.OrderItem;
import com.ecom.platform.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * WHY ONE service produces BOTH Excel and CSV, sharing the same data
 * query: both formats represent the exact same underlying report - the
 * only difference is the OUTPUT ENCODING (a real spreadsheet format vs.
 * plain delimited text). Splitting data-fetching from format-rendering
 * (see the two separate export methods below, both starting from
 * fetchOrders()) avoids duplicating the query/business logic per format.
 */
@Service
@RequiredArgsConstructor
public class SalesReportService {

    private final OrderRepository orderRepository;

    private static final String[] HEADERS = {
            "Order ID", "Date", "Customer Email", "Product", "Quantity", "Unit Price", "Line Total", "Order Status"
    };

    @Transactional(readOnly = true)
    public byte[] exportToExcel(LocalDateTime from, LocalDateTime to) {
        List<Order> orders = orderRepository.findByCreatedAtBetween(from, to);

        // WHY try-with-resources for Workbook: like PDDocument, POI's
        // Workbook holds significant in-memory/native resources that must
        // be explicitly released - not closing it is a resource leak.
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Sales Report");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowNum = 1;
            for (Order order : orders) {
                for (OrderItem item : order.getOrderItems()) {
                    Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(order.getId());
                    row.createCell(1).setCellValue(order.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
                    row.createCell(2).setCellValue(order.getUser().getEmail());
                    row.createCell(3).setCellValue(item.getProduct().getName());
                    row.createCell(4).setCellValue(item.getQuantity());
                    row.createCell(5).setCellValue(item.getPriceAtOrder().doubleValue());
                    row.createCell(6).setCellValue(
                            item.getPriceAtOrder().multiply(java.math.BigDecimal.valueOf(item.getQuantity())).doubleValue());
                    row.createCell(7).setCellValue(order.getStatus().name());
                }
            }

            // WHY auto-size AFTER all data is written, not per-row during
            // the loop: autoSizeColumn recalculates based on the WIDEST
            // content seen so far - calling it once at the end (after all
            // rows exist) is far cheaper than recalculating on every
            // single row insert, and produces the same correct result.
            for (int i = 0; i < HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new RuntimeException("Failed to generate Excel report", ex);
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportToCsv(LocalDateTime from, LocalDateTime to) {
        List<Order> orders = orderRepository.findByCreatedAtBetween(from, to);

        StringBuilder csv = new StringBuilder();
        csv.append(String.join(",", HEADERS)).append("\n");

        for (Order order : orders) {
            for (OrderItem item : order.getOrderItems()) {
                csv.append(order.getId()).append(",")
                        .append(order.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)).append(",")
                        // WHY wrap email in quotes: defends against CSV
                        // injection/formatting issues if a value ever
                        // contained a comma - emails won't, but this is
                        // the habit worth having for any text field.
                        .append("\"").append(order.getUser().getEmail()).append("\",")
                        .append("\"").append(item.getProduct().getName().replace("\"", "\"\"")).append("\",")
                        .append(item.getQuantity()).append(",")
                        .append(item.getPriceAtOrder()).append(",")
                        .append(item.getPriceAtOrder().multiply(java.math.BigDecimal.valueOf(item.getQuantity()))).append(",")
                        .append(order.getStatus().name())
                        .append("\n");
            }
        }

        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
}