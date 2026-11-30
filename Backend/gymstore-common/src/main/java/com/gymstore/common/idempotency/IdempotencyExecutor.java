package com.gymstore.common.idempotency;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.gymstore.common.exception.ConflictException;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Supplier;

/**
 * Durable replay, committed atomically with local business changes. Never
 * expire these keys silently.
 */
public class IdempotencyExecutor {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final TransactionTemplate transactions;

    public IdempotencyExecutor(JdbcTemplate jdbc, ObjectMapper mapper, PlatformTransactionManager manager) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.transactions = new TransactionTemplate(manager);
        this.transactions.setTimeout(30);
    }

    public <T> T execute(String scope, String key, Object request, Class<T> type, Supplier<T> action) {
        if (scope == null || key == null || key.isBlank() || scope.length() > 255 || key.length() > 255) {
            throw new IllegalArgumentException("Invalid operation key");
        }
        String hash = fingerprint(request);
        return transactions.execute(status -> {
            // ON CONFLICT waits for an uncommitted owner; after rollback a retry can become the owner.
            jdbc.update("INSERT INTO operation_receipts(scope, operation_key, request_hash) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                    scope, key, hash);
            var receipt = jdbc.queryForMap("SELECT request_hash, response_json FROM operation_receipts WHERE scope = ? AND operation_key = ? FOR UPDATE", scope, key);
            if (!hash.equals(receipt.get("request_hash"))) {
                throw new ConflictException("Khóa yêu cầu đã được dùng với nội dung khác. Hãy kiểm tra lần xử lý trước.");
            }
            Object response = receipt.get("response_json");
            if (response != null) {
                return decode(response.toString(), type);
            }
            T result = action.get();
            jdbc.update("UPDATE operation_receipts SET response_json = ?, completed_at = CURRENT_TIMESTAMP WHERE scope = ? AND operation_key = ?",
                    encode(result), scope, key);
            return result;
        });
    }

    /**
     * Object field ordering and decimal scale do not change request identity;
     * array order does.
     */
    public <T> Optional<T> findResult(String scope, String key, Class<T> type) {
        var results = jdbc.query("SELECT response_json FROM operation_receipts WHERE scope = ? AND operation_key = ? AND response_json IS NOT NULL",
                (rs, row) -> decode(rs.getString(1), type), scope, key);
        return results.stream().findFirst();
    }

    public String fingerprint(Object value) {
        try {
            String json = mapper.writeValueAsString(canonical(mapper.valueToTree(value)));
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot fingerprint request", e);
        }
    }

    private JsonNode canonical(JsonNode node) {
        if (node.isObject()) {
            ObjectNode result = mapper.createObjectNode();
            TreeSet<String> names = new TreeSet<>();
            node.fieldNames().forEachRemaining(names::add);
            names.forEach(name -> result.set(name, canonical(node.get(name))));
            return result;
        }
        if (node.isArray()) {
            ArrayNode result = mapper.createArrayNode();
            node.forEach(child -> result.add(canonical(child)));
            return result;
        }
        if (node.isNumber()) {
            return mapper.getNodeFactory().numberNode(node.decimalValue().stripTrailingZeros());
        }
        return node;
    }

    private String encode(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot save operation result", e);
        }
    }

    private <T> T decode(String value, Class<T> type) {
        try {
            return mapper.readValue(value, type);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot replay operation result", e);
        }
    }
}
