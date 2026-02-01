package com.afico.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Rate Limiting Filter
 * Prevents DOS attacks by limiting requests per IP
 * Simple in-memory implementation - use Redis for production clusters
 */
@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    // Configuration
    private static final int MAX_REQUESTS_PER_MINUTE = 100;
    private static final long WINDOW_SIZE_MS = 60000; // 1 minute

    // In-memory storage: IP -> RequestCounter
    private final Map<String, RequestCounter> requestCounts = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        
        String clientIp = getClientIP(request);
        
        // Skip rate limiting for health checks
        if (request.getRequestURI().contains("/actuator") || 
            request.getRequestURI().contains("/health")) {
            filterChain.doFilter(request, response);
            return;
        }

        RequestCounter counter = requestCounts.computeIfAbsent(
            clientIp, 
            k -> new RequestCounter()
        );

        if (!counter.allowRequest()) {
            response.setStatus(429); // Too Many Requests
            response.setContentType("application/json");
            response.getWriter().write(
                "{\"error\": \"Too many requests\", " +
                "\"message\": \"Rate limit exceeded. Please try again later.\", " +
                "\"retryAfter\": 60}"
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Extract client IP address
     */
    private String getClientIP(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0];
    }

    /**
     * Request counter with sliding window
     */
    private static class RequestCounter {
        private final AtomicInteger count = new AtomicInteger(0);
        private volatile long windowStart = System.currentTimeMillis();

        public synchronized boolean allowRequest() {
            long now = System.currentTimeMillis();
            
            // Reset counter if window expired
            if (now - windowStart > WINDOW_SIZE_MS) {
                count.set(0);
                windowStart = now;
            }

            // Check if limit exceeded
            if (count.get() >= MAX_REQUESTS_PER_MINUTE) {
                return false;
            }

            count.incrementAndGet();
            return true;
        }
    }

    /**
     * Cleanup old entries periodically
     */
    public void cleanup() {
        long now = System.currentTimeMillis();
        requestCounts.entrySet().removeIf(entry -> 
            now - entry.getValue().windowStart > WINDOW_SIZE_MS * 2
        );
    }
}
