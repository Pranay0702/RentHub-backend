package com.rentHub.shared.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Stops one client from flooding the API. Runs after login is checked, so users on shared Wi-Fi count separately. */
@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private final RateLimiter requests;
    private final RateLimiter writes;
    private final boolean trustForwardedFor;

    public ApiRateLimitFilter(@Value("${app.rate-limit.api-requests-per-minute:600}") int perMinute,
                              @Value("${app.rate-limit.api-writes-per-minute:120}") int writesPerMinute,
                              @Value("${app.rate-limit.trust-forwarded-for:false}") boolean trustForwardedFor) {
        this.requests = new RateLimiter(perMinute);
        this.writes = new RateLimiter(writesPerMinute);
        this.trustForwardedFor = trustForwardedFor;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/") || "OPTIONS".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        String client = user != null ? user.getName() : RateLimiter.clientIp(request, trustForwardedFor);
        boolean read = "GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod());
        if (requests.allows(client) && (read || writes.allows(client))) {
            chain.doFilter(request, response);
        } else {
            RateLimiter.reject(response);
        }
    }
}
