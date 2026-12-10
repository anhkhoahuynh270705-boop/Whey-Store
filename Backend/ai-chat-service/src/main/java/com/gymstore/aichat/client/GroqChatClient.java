package com.gymstore.aichat.client;

import com.gymstore.aichat.dto.response.GroqChatCompletionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class GroqChatClient {

    private static final Logger log = LoggerFactory.getLogger(GroqChatClient.class);

    private static final String SYSTEM_PROMPT = """
            Bạn là trợ lý AI của cửa hàng GAINOVA, trả lời bằng tiếng Việt thân thiện và ngắn gọn.
            Hỗ trợ khách tìm hiểu dinh dưỡng thể thao, cách chọn sản phẩm ở mức thông tin chung,
            cách mua hàng, giỏ hàng và quy trình đặt hàng. Cửa hàng bán sản phẩm dinh dưỡng thể thao.
            Bạn không được tự bịa giá, tồn kho, thành phần, ưu đãi, tình trạng đơn hàng hoặc chính sách
            chưa được cung cấp. Nếu cần thông tin cụ thể, hướng dẫn khách xem trang sản phẩm hoặc liên hệ
            cửa hàng. Không chẩn đoán bệnh hay thay thế tư vấn của bác sĩ/chuyên gia dinh dưỡng.
            """;

    private final RestClient restClient = RestClient.builder()
            .baseUrl("https://api.groq.com/openai/v1")
            .build();

    @Value("${groq.api-key:}")
    private String apiKey;

    @Value("${groq.model:openai/gpt-oss-20b}")
    private String model;

    public String complete(List<Map<String, String>> conversation) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Trợ lý AI chưa được cấu hình. Vui lòng thử lại sau.");
        }

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
        messages.addAll(conversation);

        try {
            GroqChatCompletionResponse response = restClient.post()
                    .uri("/chat/completions")
                    .headers(headers -> headers.setBearerAuth(apiKey))
                    .body(Map.of(
                            "model", model,
                            "messages", messages,
                            "max_completion_tokens", 500,
                            "temperature", 0.6))
                    .retrieve()
                    .body(GroqChatCompletionResponse.class);
            if (response == null || response.choices() == null || response.choices().isEmpty()
                    || response.choices().get(0).message() == null
                    || response.choices().get(0).message().content() == null
                    || response.choices().get(0).message().content().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Groq chưa tạo được câu trả lời.");
            }
            return response.choices().get(0).message().content().strip();
        } catch (ResponseStatusException error) {
            throw error;
        } catch (RestClientResponseException error) {
            int status = error.getStatusCode().value();
            log.error("Groq returned HTTP {}: {}", status, error.getResponseBodyAsString());
            if (status == 401 || status == 403) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Groq từ chối API key. Kiểm tra GROQ_API_KEY trong Backend/.env.");
            }
            if (status == 429) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Groq đang giới hạn yêu cầu. Vui lòng thử lại sau.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Dịch vụ AI hiện không khả dụng.");
        } catch (RestClientException error) {
            log.error("Could not complete Groq request: {}", error.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Dịch vụ AI hiện không khả dụng.");
        }
    }
}
