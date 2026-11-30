package com.gymstore.product.service.impl;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.gymstore.common.exception.BusinessException;
import com.gymstore.product.config.CloudinaryProperties;
import com.gymstore.product.dto.response.ImageUploadResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CloudinaryService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024; // 10 MB

    private final CloudinaryProperties props;
    private final RestClient restClient;

    public CloudinaryService(CloudinaryProperties props) {
        this.props = props;
        this.restClient = RestClient.builder()
                .baseUrl(props.getApiBaseUrl())
                .build();
    }

    public ImageUploadResponse upload(MultipartFile file) {
        ensureConfigured();
        validateFile(file);

        String originalFilename = StringUtils.hasText(file.getOriginalFilename())
                ? file.getOriginalFilename()
                : "image.png";

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(400, "Không thể đọc dữ liệu file ảnh");
        }

        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        Map<String, String> paramsToSign = new TreeMap<>();
        if (StringUtils.hasText(props.getFolder())) {
            paramsToSign.put("folder", props.getFolder().trim());
        }
        paramsToSign.put("timestamp", timestamp);
        String signature = sign(paramsToSign);

        ByteArrayResource resource = new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return originalFilename;
            }
        };

        MultipartBodyBuilder bodyBuilder = new MultipartBodyBuilder();
        MediaType partType = StringUtils.hasText(file.getContentType())
                ? MediaType.parseMediaType(file.getContentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        bodyBuilder.part("file", resource).contentType(partType);
        bodyBuilder.part("api_key", props.getApiKey());
        bodyBuilder.part("timestamp", timestamp);
        bodyBuilder.part("signature", signature);
        if (StringUtils.hasText(props.getFolder())) {
            bodyBuilder.part("folder", props.getFolder().trim());
        }

        try {
            CloudinaryUploadResult result = restClient.post()
                    .uri("/{cloudName}/image/upload", props.getCloudName())
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(bodyBuilder.build())
                    .retrieve()
                    .body(CloudinaryUploadResult.class);

            if (result == null || !StringUtils.hasText(result.secureUrl())) {
                throw new BusinessException(502, "Upload ảnh lên Cloudinary thất bại");
            }

            log.info("Uploaded image to Cloudinary: publicId={}, url={}", result.publicId(), result.secureUrl());
            return new ImageUploadResponse(result.publicId(), result.secureUrl(), originalFilename);
        } catch (RestClientResponseException e) {
            log.error("Cloudinary HTTP {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException(502, "Cloudinary trả lỗi HTTP " + e.getStatusCode().value());
        }
    }

    public void delete(String publicId) {
        if (!props.isConfigured() || !StringUtils.hasText(publicId)) {
            return;
        }
        try {
            String timestamp = String.valueOf(Instant.now().getEpochSecond());
            Map<String, String> paramsToSign = new TreeMap<>();
            paramsToSign.put("public_id", publicId);
            paramsToSign.put("timestamp", timestamp);
            String signature = sign(paramsToSign);

            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("public_id", publicId);
            form.add("api_key", props.getApiKey());
            form.add("timestamp", timestamp);
            form.add("signature", signature);

            restClient.post()
                    .uri("/{cloudName}/image/destroy", props.getCloudName())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Deleted image from Cloudinary: publicId={}", publicId);
        } catch (Exception e) {
            log.warn("Failed to delete image {} from Cloudinary: {}", publicId, e.getMessage());
        }
    }

    private void ensureConfigured() {
        if (!props.isConfigured()) {
            throw new BusinessException(
                    503,
                    "Chưa cấu hình Cloudinary (thiếu CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY hoặc CLOUDINARY_API_SECRET)");
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "File ảnh không được để trống");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BusinessException(400, "Kích thước ảnh tối đa là 10MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new BusinessException(400, "Chỉ chấp nhận định dạng file ảnh");
        }
    }

    private String sign(Map<String, String> sortedParams) {
        String payload = sortedParams.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&")) + props.getApiSecret();
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 algorithm unavailable", e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CloudinaryUploadResult(
            @JsonProperty("public_id") String publicId,
            @JsonProperty("secure_url") String secureUrl,
            @JsonProperty("original_filename") String originalFilename
    ) {}
}
