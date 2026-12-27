package com.rentHub.shared.filter;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.time.Duration;

/** Counts requests per client. Idle clients are forgotten, so memory use stays small. */
class RateLimiter {

    private final int perMinute;
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .maximumSize(100_000).expireAfterAccess(Duration.ofMinutes(2)).build();

    RateLimiter(int perMinute) {
        this.perMinute = perMinute;
    }

    boolean allows(String client) {
        return buckets.get(client, k -> Bucket.builder().addLimit(Bandwidth.builder()
                .capacity(perMinute)
                .refillGreedy(perMinute, Duration.ofMinutes(1))
                .build()).build()).tryConsume(1);
    }

    static void reject(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", "60");
        response.setContentType("application/json");
        response.getWriter().write(
                "{\"success\":false,\"message\":\"Too many requests. Please wait a minute before trying again.\"}");
    }

    /**
     * A client can send any X-Forwarded-For value, so it is only read behind a trusted proxy.
     * The proxy adds the real address at the end; everything before it may be invented.
     */
    static String clientIp(HttpServletRequest request, boolean trustForwardedFor) {
        String forwarded = trustForwardedFor ? request.getHeader("X-Forwarded-For") : null;
        return forwarded != null && !forwarded.isBlank()
                ? forwarded.substring(forwarded.lastIndexOf(',') + 1).trim()
                : request.getRemoteAddr();
    }
}
