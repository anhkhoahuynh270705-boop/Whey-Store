package com.gymstore.gateway.dao;

import com.gymstore.gateway.dto.response.UserAccountDto;
import com.gymstore.gateway.dto.response.UserAccountRow;
import com.gymstore.gateway.mapper.UserMapper;
import jakarta.annotation.PostConstruct;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Slf4j
@Repository
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AppUserDao {

    JdbcClient jdbcClient;
    UserMapper userMapper;

    @PostConstruct
    void ensureSchema() {
        try {
            jdbcClient.sql("ALTER TABLE app_users ADD COLUMN IF NOT EXISTS avatar_url TEXT").update();
        } catch (Exception e) {
            log.warn("ensureSchema() avatar_url: {}", e.getMessage());
        }
    }

    public void save(UserAccountDto user) {
        final String sql = """
                INSERT INTO app_users (id, username, email, full_name, phone, role, status, updated_at)
                VALUES (:id, :username, :email, :fullName, :phone, :role, :status, CURRENT_TIMESTAMP)
                ON CONFLICT (username) DO UPDATE
                    SET email      = EXCLUDED.email,
                        full_name  = EXCLUDED.full_name,
                        phone      = COALESCE(EXCLUDED.phone, app_users.phone),
                        role       = EXCLUDED.role,
                        status     = EXCLUDED.status,
                        updated_at = CURRENT_TIMESTAMP
                """;
        try {
            jdbcClient.sql(sql)
                    .param("id", user.id())
                    .param("username", user.username())
                    .param("email", user.email())
                    .param("fullName", user.fullName())
                    .param("phone", user.phone())
                    .param("role", user.role() != null ? user.role().name() : "CUSTOMER")
                    .param("status", user.status() != null ? user.status() : "ACTIVE")
                    .update();
        } catch (Exception e) {
            log.error("save() user '{}': {}", user.username(), e.getMessage(), e);
        }
    }

    public boolean updateStatus(String id, String status) {
        final String sql = "UPDATE app_users SET status = :status, updated_at = CURRENT_TIMESTAMP WHERE id = :id";
        try {
            return jdbcClient.sql(sql)
                    .param("status", status)
                    .param("id", id)
                    .update() > 0;
        } catch (Exception e) {
            log.error("updateStatus() id='{}': {}", id, e.getMessage(), e);
            return false;
        }
    }

    public boolean existsByEmailExcludingId(String email, String excludeId) {
        if (email == null || email.isBlank()) {
            return false;
        }
        final String sql = "SELECT COUNT(1) FROM app_users WHERE LOWER(email) = LOWER(:email) AND id <> :id";
        try {
            Integer count = jdbcClient.sql(sql)
                    .param("email", email)
                    .param("id", excludeId)
                    .query(Integer.class)
                    .single();
            return count != null && count > 0;
        } catch (Exception e) {
            log.error("existsByEmailExcludingId() email='{}': {}", email, e.getMessage(), e);
            return false;
        }
    }

    public boolean updateUsername(String id, String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        final String sql = "UPDATE app_users SET username = :username, updated_at = CURRENT_TIMESTAMP WHERE id = :id";
        try {
            return jdbcClient.sql(sql)
                    .param("username", username)
                    .param("id", id)
                    .update() > 0;
        } catch (Exception e) {
            log.warn("updateUsername() id='{}': {}", id, e.getMessage());
            return false;
        }
    }

    public boolean update(String id, String fullName, String email, String phone, String role, String address, String avatarUrl) {
        final String sql = """
                UPDATE app_users
                SET full_name = :fullName, email = :email, phone = :phone, role = :role, address = :address, avatar_url = :avatarUrl, updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        try {
            return jdbcClient.sql(sql)
                    .param("fullName", fullName)
                    .param("email", email)
                    .param("phone", phone)
                    .param("role", role)
                    .param("address", address)
                    .param("avatarUrl", avatarUrl)
                    .param("id", id)
                    .update() > 0;
        } catch (Exception e) {
            log.error("update() id='{}': {}", id, e.getMessage(), e);
            return false;
        }
    }

    public boolean deleteById(String id) {
        final String sql = "DELETE FROM app_users WHERE id = :id";
        try {
            return jdbcClient.sql(sql)
                    .param("id", id)
                    .update() > 0;
        } catch (Exception e) {
            log.error("deleteById() id='{}': {}", id, e.getMessage(), e);
            return false;
        }
    }

    public List<UserAccountDto> findAll() {
        final String sql = """
                SELECT id, username, email, full_name, phone, role, status, created_at, address, avatar_url
                FROM app_users
                ORDER BY created_at DESC
                """;
        try {
            return jdbcClient.sql(sql)
                    .query((rs, rowNum) -> mapRow(rs))
                    .list();
        } catch (Exception e) {
            log.error("findAll(): {}", e.getMessage(), e);
            return List.of();
        }
    }

    public Optional<UserAccountDto> findById(String id) {
        final String sql = """
                SELECT id, username, email, full_name, phone, role, status, created_at, address, avatar_url
                FROM app_users WHERE id = :id
                """;
        try {
            return jdbcClient.sql(sql)
                    .param("id", id)
                    .query((rs, rowNum) -> mapRow(rs))
                    .optional();
        } catch (Exception e) {
            log.error("findById() id='{}': {}", id, e.getMessage(), e);
            return Optional.empty();
        }
    }

    private UserAccountDto mapRow(ResultSet rs) throws SQLException {
        Timestamp timestamp = rs.getTimestamp("created_at");
        UserAccountRow row = new UserAccountRow(
                rs.getString("id"),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("full_name"),
                rs.getString("phone"),
                rs.getString("role"),
                rs.getString("status"),
                timestamp != null ? timestamp.toLocalDateTime() : null,
                rs.getString("address"),
                rs.getString("avatar_url"));
        return userMapper.fromRow(row);
    }
}
