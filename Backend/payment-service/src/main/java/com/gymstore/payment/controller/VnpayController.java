package com.gymstore.payment.controller;

import com.gymstore.payment.service.impl.VnpayService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import com.gymstore.payment.dto.PaymentLink;

import lombok.AccessLevel;

@RestController
@RequestMapping("/api/payments/vnpay")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class VnpayController {

    VnpayService vnpay;

    @PostMapping("/orders/{orderId}")
    @PreAuthorize("isAuthenticated()")
    public PaymentLink create(@PathVariable Long orderId, HttpServletRequest request,
            @RequestParam(defaultValue = "") String bankCode) {
        return vnpay.createLink(orderId, request.getRemoteAddr(), bankCode);
    }

    @GetMapping("/orders/{orderId}/status")
    @PreAuthorize("isAuthenticated()")
    public Map<String, String> status(@PathVariable Long orderId) {
        return vnpay.status(orderId);
    }

    @GetMapping("/ipn")
    public Map<String, String> ipn(HttpServletRequest request) {
        var fields = fields(request);
        if (fields == null) {
            return Map.of("RspCode", "97", "Message", "Duplicate parameters");
        }
        return vnpay.receiveIpn(fields);
    }

    @GetMapping("/return")
    public ResponseEntity<Void> returned(HttpServletRequest request) {
        var fields = fields(request);
        return ResponseEntity.status(303).location(URI.create(vnpay.returnLocation(fields == null ? Map.of() : fields))).build();
    }

    private Map<String, String> fields(HttpServletRequest request) {
        Map<String, String> fields = new HashMap<>();
        for (var entry : request.getParameterMap().entrySet()) {
            if (!entry.getKey().startsWith("vnp_")) {
                continue;
            }
            if (entry.getValue().length != 1) {
                return null;
            }
            fields.put(entry.getKey(), entry.getValue()[0]);
        }
        return fields;
    }
}
