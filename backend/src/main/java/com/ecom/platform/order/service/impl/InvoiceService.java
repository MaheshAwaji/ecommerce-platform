package com.ecom.platform.order.service.impl;

import com.ecom.platform.common.exception.ResourceNotFoundException;
import com.ecom.platform.order.entity.Order;
import com.ecom.platform.order.entity.OrderItem;
import com.ecom.platform.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

/**
 * WHY PDFBox's LOW-LEVEL API (manually positioning text at x/y
 * coordinates) instead of a templating approach: for a single, fairly
 * simple document like an invoice, direct positioning is straightforward
 * and dependency-light. For more complex, frequently-changing documents
 * (marketing materials, multi-page reports), a templating library like
 * JasperReports or generating HTML then converting to PDF would scale
 * better - but that's meaningfully more setup for what's needed here.
 */
@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final OrderRepository orderRepository;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    @Transactional(readOnly = true)
    public byte[] generateInvoice(Long orderId) {
        Order order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        // WHY try-with-resources for PDDocument: PDFBox documents hold
        // native memory/file handles - not closing them leaks resources
        // just like an unclosed database connection or file stream would.
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                float margin = 50;
                float yPosition = page.getMediaBox().getHeight() - margin;
                float pageWidth = page.getMediaBox().getWidth() - 2 * margin;

                var boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
                var regularFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

                // Header
                content.beginText();
                content.setFont(boldFont, 20);
                content.newLineAtOffset(margin, yPosition);
                content.showText("ShopEase - Invoice");
                content.endText();
                yPosition -= 35;

                // Order metadata
                content.beginText();
                content.setFont(regularFont, 11);
                content.newLineAtOffset(margin, yPosition);
                content.showText("Order #" + order.getId());
                content.endText();
                yPosition -= 16;

                content.beginText();
                content.setFont(regularFont, 11);
                content.newLineAtOffset(margin, yPosition);
                content.showText("Date: " + order.getCreatedAt().format(DATE_FMT));
                content.endText();
                yPosition -= 16;

                content.beginText();
                content.setFont(regularFont, 11);
                content.newLineAtOffset(margin, yPosition);
                content.showText("Billed to: " + order.getUser().getName() + " (" + order.getUser().getEmail() + ")");
                content.endText();
                yPosition -= 30;

                // Table header
                content.setLineWidth(1f);
                content.moveTo(margin, yPosition);
                content.lineTo(margin + pageWidth, yPosition);
                content.stroke();
                yPosition -= 18;

                content.beginText();
                content.setFont(boldFont, 10);
                content.newLineAtOffset(margin, yPosition);
                content.showText("Item");
                content.newLineAtOffset(280, 0);
                content.showText("Qty");
                content.newLineAtOffset(60, 0);
                content.showText("Price");
                content.newLineAtOffset(80, 0);
                content.showText("Total");
                content.endText();
                yPosition -= 8;

                content.moveTo(margin, yPosition);
                content.lineTo(margin + pageWidth, yPosition);
                content.stroke();
                yPosition -= 18;

                // Line items
                for (OrderItem item : order.getOrderItems()) {
                    content.beginText();
                    content.setFont(regularFont, 10);
                    content.newLineAtOffset(margin, yPosition);
                    // WHY truncate long product names: fixed x-offsets for
                    // the Qty/Price/Total columns mean an overly long name
                    // would visually overlap the next column - a real
                    // production invoice would wrap text properly instead.
                    String name = item.getProduct().getName();
                    content.showText(name.length() > 35 ? name.substring(0, 32) + "..." : name);
                    content.newLineAtOffset(280, 0);
                    content.showText(String.valueOf(item.getQuantity()));
                    content.newLineAtOffset(60, 0);
                    content.showText("$" + item.getPriceAtOrder());
                    content.newLineAtOffset(80, 0);
                    content.showText("$" + item.getPriceAtOrder().multiply(
                            java.math.BigDecimal.valueOf(item.getQuantity())));
                    content.endText();
                    yPosition -= 20;
                }

                yPosition -= 10;
                content.moveTo(margin, yPosition);
                content.lineTo(margin + pageWidth, yPosition);
                content.stroke();
                yPosition -= 25;

                // Total
                content.beginText();
                content.setFont(boldFont, 13);
                content.newLineAtOffset(margin + pageWidth - 150, yPosition);
                content.showText("Total: $" + order.getTotalAmount());
                content.endText();
            }

            document.save(outputStream);
            return outputStream.toByteArray();

        } catch (IOException ex) {
            throw new RuntimeException("Failed to generate invoice PDF for order " + orderId, ex);
        }
    }
}