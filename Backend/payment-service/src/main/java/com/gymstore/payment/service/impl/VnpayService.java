package com.gymstore.payment.service.impl;

import com.gymstore.common.exception.ConflictException;
import com.gymstore.common.exception.ResourceNotFoundException;
import com.gymstore.payment.config.VnpayConfig;
import com.gymstore.payment.enums.PaymentStatus;
import com.gymstore.payment.repository.PaymentRepository;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.gymstore.payment.dto.PaymentLink;
import com.gymstore.payment.entity.Payment;
import com.gymstore.payment.service.VnpaySigner;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class VnpayService {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    VnpayConfig config;
    PaymentRepository payments;
    PaymentOrderAccess orderAccess;

    @Transactional
    public PaymentLink createLink(Long orderId, String ip) {
        return createLink(orderId, ip, "");
    }

    @Transactional
    public PaymentLink createLink(Long orderId, String ip, String bankCode) {
        bankCode = bankCode == null ? "" : bankCode.trim();
        if (!java.util.Set.of("", "VNPAYQR", "VNBANK").contains(bankCode)) {
            throw new ConflictException("Hình thức thanh toán VNPAY không hợp lệ");
        }
        if (config.getTmnCode().isBlank() || config.getHashSecret().isBlank()) {
            throw new ConflictException("VNPAY chưa được cấu hình tài khoản sandbox");
        }
        var order = orderAccess.ownedOrder(orderId);
        if (!"VNPAY".equals(order.paymentMethod()) || (!"PENDING".equals(order.status()) && !"PAYMENT_FAILED".equals(order.status()))) {
            throw new ConflictException("Đơn hàng không ở trạng thái chờ thanh toán VNPAY");
        }
        var payment = payments.findLockedByOrderId(String.valueOf(orderId))
                .orElseThrow(() -> new ConflictException("Thanh toán đang được khởi tạo. Vui lòng thử lại sau."));
        if (!"VNPAY".equals(payment.getPaymentMethod()) || payment.getStatus() == PaymentStatus.SUCCESS
                || payment.getAmount().compareTo(order.totalAmount()) != 0 || payment.getAmount().signum() <= 0) {
            throw new ConflictException("Thanh toán không hợp lệ hoặc đã được xử lý");
        }

        if ("PAYMENT_FAILED".equals(order.status())) {
            orderAccess.updateOrderStatus(orderId, "PENDING", "Khách hàng bấm thanh toán lại qua VNPAY");
        }

        // Tạo mã giao dịch mới và chuyển trạng thái về PENDING khi thanh toán
        payment.setStatus(PaymentStatus.PENDING);
        payment.setGatewayReference(UUID.randomUUID().toString().replace("-", ""));
        payment.setGatewayCreatedAt(LocalDateTime.now(VN));
        payments.save(payment);

        var expires = payment.getGatewayCreatedAt().plusMinutes(10);
        if (!expires.isAfter(LocalDateTime.now(VN))) {
            throw new ConflictException("Phiên VNPAY đã hết hạn. Vui lòng liên hệ hỗ trợ kiểm tra giao dịch trước khi thanh toán lại.");
        }
        Map<String, String> fields = new TreeMap<>();
        fields.put("vnp_Version", "2.1.0");
        fields.put("vnp_Command", "pay");
        fields.put("vnp_TmnCode", config.getTmnCode());
        fields.put("vnp_Amount", payment.getAmount().multiply(BigDecimal.valueOf(100)).toBigIntegerExact().toString());
        fields.put("vnp_CurrCode", "VND");
        if (!bankCode.isEmpty()) {
            fields.put("vnp_BankCode", bankCode);
        }
        fields.put("vnp_TxnRef", payment.getGatewayReference());
        fields.put("vnp_OrderInfo", "Thanh toan don hang " + order.orderNumber());
        fields.put("vnp_OrderType", "other");
        fields.put("vnp_Locale", "vn");
        fields.put("vnp_ReturnUrl", config.getReturnUrl());
        fields.put("vnp_IpAddr", ip.contains(":") ? "127.0.0.1" : ip);
        fields.put("vnp_CreateDate", DATE.format(payment.getGatewayCreatedAt()));
        fields.put("vnp_ExpireDate", DATE.format(expires));
        return new PaymentLink(config.getPaymentUrl() + "?" + VnpaySigner.query(fields)
                + "&vnp_SecureHash=" + VnpaySigner.sign(fields, config.getHashSecret()));
    }

    @Transactional
    public Map<String, String> receiveIpn(Map<String, String> fields) {
        if (!VnpaySigner.valid(fields, config.getHashSecret()) || !config.getTmnCode().equals(fields.get("vnp_TmnCode"))) {
            return reply("97", "Invalid signature");
        }
        var found = payments.findLockedByGatewayReference(fields.get("vnp_TxnRef"));
        if (found.isEmpty()) {
            return reply("01", "Order not found");
        }
        var payment = found.get();
        try {
            String amount = fields.getOrDefault("vnp_Amount", "");
            if (!amount.matches("[0-9]+") || new BigDecimal(amount).compareTo(payment.getAmount().multiply(BigDecimal.valueOf(100))) != 0) {
                return reply("04", "Invalid amount");
            }
        } catch (NumberFormatException ex) {
            return reply("04", "Invalid amount");
        }
        if (!"VNPAY".equals(payment.getPaymentMethod())) {
            return reply("01", "Invalid payment method");
        }
        if (payment.getStatus() != PaymentStatus.PENDING) {
            return reply("02", "Order already confirmed");
        }
        String response = fields.get("vnp_ResponseCode");
        String status = fields.get("vnp_TransactionStatus");
        String transaction = fields.get("vnp_TransactionNo");
        if (response == null || !response.matches("[0-9]{2}") || status == null || !status.matches("[0-9]{2}")) {
            return reply("99", "Invalid result");
        }
        boolean success = "00".equals(response) && "00".equals(status);
        if (success && (transaction == null || !transaction.matches("[0-9]{1,15}") || "0".equals(transaction))) {
            return reply("99", "Invalid transaction");
        }
        if (success) {
            finalizePaymentSuccess(payment, transaction);
        } else {
            finalizePaymentFailed(payment, transaction, response, status);
        }
        return reply("00", "Confirm success");
    }

    @Transactional
    public String processReturn(Map<String, String> fields) {
        String base = config.getFrontendUrl().replaceAll("/+$", "");
        if (!VnpaySigner.valid(fields, config.getHashSecret()) || !config.getTmnCode().equals(fields.get("vnp_TmnCode"))) {
            return base + "/orders?paymentReturn=invalid";
        }
        String txnRef = fields.get("vnp_TxnRef");
        if (txnRef == null) {
            return base + "/orders?paymentReturn=invalid";
        }
        var found = payments.findLockedByGatewayReference(txnRef);
        if (found.isEmpty()) {
            return base + "/orders?paymentReturn=not_found";
        }
        var payment = found.get();
        String response = fields.get("vnp_ResponseCode");
        String status = fields.get("vnp_TransactionStatus");
        String transaction = fields.get("vnp_TransactionNo");

        boolean success = "00".equals(response) && "00".equals(status);

        if (payment.getStatus() == PaymentStatus.PENDING) {
            if (success) {
                finalizePaymentSuccess(payment, transaction);
            } else {
                finalizePaymentFailed(payment, transaction, response, status);
            }
        }

        if (success || payment.getStatus() == PaymentStatus.SUCCESS) {
            return base + "/orders/" + payment.getOrderId() + "?paymentReturn=success";
        } else {
            return base + "/orders/" + payment.getOrderId() + "?paymentReturn=failed";
        }
    }

    @Transactional
    public String returnLocation(Map<String, String> fields) {
        return processReturn(fields);
    }

    private void finalizePaymentSuccess(Payment payment, String transaction) {
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTransactionId(transaction);
        payment.setProviderResponse("SUCCESS");
        payments.save(payment);

        try {
            Long orderId = Long.parseLong(payment.getOrderId());
            orderAccess.updateOrderStatus(orderId, "AWAITING_DELIVERY", "Đã xác nhận thanh toán qua VNPAY");
            var order = orderAccess.getOrderInternal(orderId);
            if (order != null) {
                orderAccess.sendPaymentSuccessNotification(order.userId(), orderId, order.orderNumber(), payment.getAmount());
            }
        } catch (Exception ex) {
            // log and continue
        }
    }

    private void finalizePaymentFailed(com.gymstore.payment.entity.Payment payment, String transaction, String response, String status) {
        payment.setStatus(PaymentStatus.FAILED);
        payment.setTransactionId(transaction);
        payment.setProviderResponse("VNPAY_" + response + "_" + status);
        payments.save(payment);

        try {
            Long orderId = Long.parseLong(payment.getOrderId());
            orderAccess.updateOrderStatus(orderId, "PAYMENT_FAILED",
                    "Thanh toán qua VNPAY không thành công (" + response + "). Vui lòng thanh toán lại trong vòng 10 phút.");
        } catch (Exception ex) {
            // log error
        }
    }

    @Transactional(readOnly = true)
    public Map<String, String> status(Long orderId) {
        orderAccess.ownedOrder(orderId);
        var p = payments.findByOrderId(String.valueOf(orderId))
                .orElseThrow(() -> new ResourceNotFoundException("Payment", orderId));
        // Legacy simulated payments have no gateway reference; never present them as verified IPN payments.
        if ("VNPAY".equals(p.getPaymentMethod()) && p.getStatus() == PaymentStatus.SUCCESS
                && p.getGatewayReference() == null) {
            return Map.of("status", "UNVERIFIED", "method", p.getPaymentMethod(),
                    "message", "Giao dịch cũ chưa có xác nhận VNPAY. Vui lòng liên hệ hỗ trợ đối soát.");
        }
        return Map.of("status", p.getStatus().name(), "method", p.getPaymentMethod(),
                "message", p.getProviderResponse() == null ? "" : p.getProviderResponse());
    }

    private Map<String, String> reply(String code, String message) {
        return Map.of("RspCode", code, "Message", message);
    }
}
