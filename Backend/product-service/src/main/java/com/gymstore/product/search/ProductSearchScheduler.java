package com.gymstore.product.search;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class ProductSearchScheduler {
    private final ProductSearchIndexService index;
    private int failures;
    private long retryAt;

    @Scheduled(fixedDelayString = "${product.search.sync-delay-ms:3000}")
    public void sync() {
        if (System.currentTimeMillis() < retryAt) return;
        try {
            index.processPending();
            failures = 0;
        } catch (RuntimeException ex) {
            long delay = Math.min(60_000L, 3000L << Math.min(failures++, 5));
            retryAt = System.currentTimeMillis() + delay;
            Throwable cause = ex;
            while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
            // ES errors can embed complete documents (including base64 images). Do not log them.
            String message = String.valueOf(cause.getMessage());
            int preview = message.indexOf("Preview of field's value:");
            if (preview >= 0) message = message.substring(0, preview);
            if (message.length() > 240) message = message.substring(0, 240);
            log.warn("Product search sync failed; changes retained, retry in {} ms ({}): {}",
                    delay, cause.getClass().getSimpleName(), message);
        }
    }
}
