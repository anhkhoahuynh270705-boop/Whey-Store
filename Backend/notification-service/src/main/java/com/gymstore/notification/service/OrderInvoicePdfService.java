package com.gymstore.notification.service;

import com.gymstore.common.event.OrderCompletedEvent;
import com.gymstore.common.event.OrderItemEvent;
import com.gymstore.common.event.ShippingAddressEvent;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Builds a Vietnamese, Unicode PDF receipt from the immutable order event. */
@Service
public class OrderInvoicePdfService {

    private static final BaseColor NAVY = new BaseColor(24, 39, 63);
    private static final BaseColor ORANGE = new BaseColor(232, 102, 36);
    private static final BaseColor LIGHT = new BaseColor(245, 247, 250);
    private static final BaseColor MUTED = new BaseColor(99, 110, 126);
    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm 'ICT'").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    public byte[] createInvoice(OrderCompletedEvent event) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            BaseFont baseFont = BaseFont.createFont("DejaVuSans.ttf", BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED, false,
                    new ClassPathResource("fonts/DejaVuSans.ttf").getInputStream().readAllBytes(), null);
            Font title = new Font(baseFont, 22, Font.BOLD, NAVY);
            Font section = new Font(baseFont, 11, Font.BOLD, NAVY);
            Font regular = new Font(baseFont, 9, Font.NORMAL, NAVY);
            Font small = new Font(baseFont, 8, Font.NORMAL, MUTED);
            Font whiteBold = new Font(baseFont, 8, Font.BOLD, BaseColor.WHITE);
            Font totalFont = new Font(baseFont, 11, Font.BOLD, ORANGE);

            Document document = new Document(com.itextpdf.text.PageSize.A4, 42, 42, 42, 42);
            PdfWriter.getInstance(document, output);
            document.open();

            Paragraph brand = new Paragraph("GAINOVA  |  DINH DƯỠNG THỂ THAO", new Font(baseFont, 9, Font.BOLD, ORANGE));
            brand.setSpacingAfter(10);
            document.add(brand);
            Paragraph heading = new Paragraph("HÓA ĐƠN BÁN HÀNG", title);
            heading.setSpacingAfter(4);
            document.add(heading);
            Paragraph subheading = new Paragraph("Phiếu xác nhận và chi tiết đơn hàng", small);
            subheading.setSpacingAfter(20);
            document.add(subheading);

            PdfPTable metadata = new PdfPTable(new float[]{1, 1});
            metadata.setWidthPercentage(100);
            metadata.setSpacingAfter(18);
            addInfo(metadata, "Mã đơn hàng", value(event.orderNumber()), section, regular);
            addInfo(metadata, "Ngày đặt hàng", event.orderTime() == null ? "—" : DATE_TIME.format(event.orderTime()), section, regular);
            addInfo(metadata, "Phương thức thanh toán", value(event.paymentMethod()), section, regular);
            addInfo(metadata, "Trạng thái", "Đặt hàng thành công", section, regular);
            document.add(metadata);

            document.add(new Paragraph("THÔNG TIN NGƯỜI NHẬN", section));
            ShippingAddressEvent address = event.shippingAddress();
            PdfPTable recipient = new PdfPTable(1);
            recipient.setWidthPercentage(100);
            recipient.setSpacingBefore(7);
            recipient.setSpacingAfter(18);
            String recipientName = address != null && hasText(address.fullName()) ? address.fullName() : value(event.fullName());
            String recipientPhone = address == null ? "—" : value(address.phone());
            String recipientAddress = address == null ? "—" : joinAddress(address);
            String note = address == null || !hasText(address.note()) ? "—" : address.note();
            addRecipientLine(recipient, "Người nhận", recipientName, regular, small);
            addRecipientLine(recipient, "Điện thoại", recipientPhone, regular, small);
            addRecipientLine(recipient, "Địa chỉ giao hàng", recipientAddress, regular, small);
            addRecipientLine(recipient, "Ghi chú", note, regular, small);
            document.add(recipient);

            document.add(new Paragraph("CHI TIẾT SẢN PHẨM", section));
            PdfPTable items = new PdfPTable(new float[]{0.55f, 3.5f, 0.7f, 1.4f, 1.5f});
            items.setWidthPercentage(100);
            items.setSpacingBefore(8);
            items.setSpacingAfter(10);
            addHeader(items, "#", whiteBold);
            addHeader(items, "Sản phẩm", whiteBold);
            addHeader(items, "SL", whiteBold);
            addHeader(items, "Đơn giá", whiteBold);
            addHeader(items, "Thành tiền", whiteBold);
            int index = 1;
            if (event.items() != null) {
                for (OrderItemEvent item : event.items()) {
                    addItemCell(items, String.valueOf(index++), regular, Element.ALIGN_CENTER);
                    addItemCell(items, value(item.productName()), regular, Element.ALIGN_LEFT);
                    addItemCell(items, String.valueOf(item.quantity()), regular, Element.ALIGN_CENTER);
                    addItemCell(items, money(item.unitPrice()), regular, Element.ALIGN_RIGHT);
                    addItemCell(items, money(item.subtotal()), regular, Element.ALIGN_RIGHT);
                }
            }
            PdfPCell totalLabel = new PdfPCell(new Phrase("TỔNG THANH TOÁN", section));
            totalLabel.setColspan(4);
            totalLabel.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalLabel.setPadding(10);
            totalLabel.setBackgroundColor(LIGHT);
            items.addCell(totalLabel);
            PdfPCell total = new PdfPCell(new Phrase(money(event.totalAmount()), totalFont));
            total.setHorizontalAlignment(Element.ALIGN_RIGHT);
            total.setPadding(10);
            total.setBackgroundColor(LIGHT);
            items.addCell(total);
            document.add(items);

            Paragraph noteText = new Paragraph("Cảm ơn bạn đã mua sắm tại GAINOVA. Đây là phiếu xác nhận đơn hàng, không thay thế hóa đơn giá trị gia tăng.", small);
            noteText.setSpacingBefore(18);
            document.add(noteText);
            document.close();
            return output.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tạo hóa đơn PDF cho đơn " + event.orderNumber(), e);
        }
    }

    private static void addInfo(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(new BaseColor(225, 230, 236));
        cell.setPadding(10);
        cell.addElement(new Paragraph(label, labelFont));
        cell.addElement(new Paragraph(value, valueFont));
        table.addCell(cell);
    }

    private static void addRecipientLine(PdfPTable table, String label, String value, Font font, Font muted) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(new BaseColor(225, 230, 236));
        cell.setPadding(8);
        cell.addElement(new Paragraph(label, muted));
        cell.addElement(new Paragraph(value, font));
        table.addCell(cell);
    }

    private static void addHeader(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(NAVY);
        cell.setPadding(8);
        cell.setBorderColor(NAVY);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        table.addCell(cell);
    }

    private static void addItemCell(PdfPTable table, String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(8);
        cell.setBorderColor(new BaseColor(225, 230, 236));
        cell.setHorizontalAlignment(alignment);
        table.addCell(cell);
    }

    private static String joinAddress(ShippingAddressEvent address) {
        return java.util.stream.Stream.of(address.addressLine(), address.ward(), address.district(), address.city())
                .filter(OrderInvoicePdfService::hasText)
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getNumberInstance(VIETNAMESE).format(amount == null ? BigDecimal.ZERO : amount) + " ₫";
    }

    private static String value(String value) {
        return hasText(value) ? value : "—";
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
