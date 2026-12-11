package com.gymstore.bff.config;

import com.gymstore.bff.dto.request.RegisterRequest;
import com.gymstore.bff.dto.request.AdminCreateUserRequest;
import com.gymstore.bff.enums.UserRole;
import com.gymstore.bff.service.KeycloakUserService;
import com.gymstore.bff.service.UserService;

import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

import lombok.AccessLevel;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SampleAccountDbInitializer implements ApplicationRunner {

    UserService userService;
    KeycloakUserService keycloakService;

    private static final List<String[]> ACCOUNTS = List.of(
            new String[] { "admin", "admin@gymstore.vn", "Admin GymStore", "admin", "ADMIN" },
            new String[] { "staff", "staff@gymstore.vn", "Staff GymStore", "staff", "STAFF" },
            new String[] { "customer", "customer@gymstore.vn", "Nguyen Van A", "customer", "CUSTOMER" });

    @Override
    public void run(ApplicationArguments args) {
        Thread t = new Thread(this::seedWithRetry, "sample-account-seeder");
        t.setDaemon(true);
        t.start();
    }

    private void seedWithRetry() {
        int maxRetries = 15;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                // Kiểm tra Keycloak đã sẵn sàng chưa
                if (!keycloakService.isAvailable()) {
                    throw new RuntimeException("Keycloak chưa sẵn sàng");
                }

                for (String[] acc : ACCOUNTS) {
                    seedOne(acc[0], acc[1], acc[2], acc[3], UserRole.valueOf(acc[4]));
                }
                log.info("[Seeder] Đã đồng bộ tài khoản mẫu: admin, staff, customer");
                return;

            } catch (Exception e) {
                log.debug("[Seeder] Thử lần {}/{}: {}", attempt, maxRetries, e.getMessage());
                sleep(4000);
            }
        }
        log.warn("[Seeder] Không thể seed sau {} lần thử", maxRetries);
    }

    private void seedOne(String username, String email, String fullName, String password, UserRole role) {
        try {
            if (role == UserRole.CUSTOMER) {
                userService.register(new RegisterRequest(username, email, password, fullName, null));
            } else {
                userService.adminCreate(new AdminCreateUserRequest(username, email, password, fullName, role));
            }
            log.info("[Seeder] Tạo tài khoản '{}' ({})", username, role);
        } catch (IllegalStateException e) {
            // Tài khoản đã tồn tại — bỏ qua
            log.debug("[Seeder] '{}' đã tồn tại, bỏ qua", username);
        } catch (Exception e) {
            log.error("[Seeder] Lỗi seed '{}': {}", username, e.getMessage());
        }
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
