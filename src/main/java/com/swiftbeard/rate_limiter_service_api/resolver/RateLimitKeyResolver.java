package com.swiftbeard.rate_limiter_service_api.resolver;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Resolver for extracting rate limit keys from HTTP requests.
 * Supports multiple strategies for identifying clients.
 */
@Slf4j
@Component
public class RateLimitKeyResolver {

    /**
     * Resolve rate limit key based on strategy
     *
     * @param request       HTTP request
     * @param strategy      Key resolution strategy
     * @param customExpression Custom expression for CUSTOM strategy
     * @return Resolved key
     */
    public String resolveKey(HttpServletRequest request, String strategy, String customExpression) {
        return switch (strategy.toUpperCase()) {
            case "IP" -> resolveByIp(request);
            case "USER" -> resolveByUser(request);
            case "API_KEY" -> resolveByApiKey(request);
            case "CUSTOM" -> resolveByCustom(request, customExpression);
            default -> {
                log.warn("Unknown key resolver strategy: {}, falling back to IP", strategy);
                yield resolveByIp(request);
            }
        };
    }

    /**
     * Resolve key by client IP address
     * Considers X-Forwarded-For and X-Real-IP headers for proxied requests
     */
    private String resolveByIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");

        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }

        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }

        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }

        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }

        // Handle multiple IPs in X-Forwarded-For
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }

        return "ip:" + (ip != null ? ip : "unknown");
    }

    /**
     * Resolve key by authenticated user
     * Looks for user identifier in headers or authentication context
     */
    private String resolveByUser(HttpServletRequest request) {
        // Try X-User-ID header first
        String userId = request.getHeader("X-User-ID");

        if (userId == null || userId.isEmpty()) {
            // Try to get from principal if available
            if (request.getUserPrincipal() != null) {
                userId = request.getUserPrincipal().getName();
            }
        }

        if (userId == null || userId.isEmpty()) {
            // Fall back to session ID
            if (request.getSession(false) != null) {
                userId = request.getSession().getId();
            }
        }

        // If still no user ID, fall back to IP
        if (userId == null || userId.isEmpty()) {
            log.debug("No user ID found, falling back to IP-based rate limiting");
            return resolveByIp(request);
        }

        return "user:" + userId;
    }

    /**
     * Resolve key by API key
     * Looks for API key in headers or query parameters
     */
    private String resolveByApiKey(HttpServletRequest request) {
        String apiKey = request.getHeader("X-API-Key");

        if (apiKey == null || apiKey.isEmpty()) {
            apiKey = request.getHeader("Authorization");
            if (apiKey != null && apiKey.startsWith("Bearer ")) {
                apiKey = apiKey.substring(7);
            }
        }

        if (apiKey == null || apiKey.isEmpty()) {
            apiKey = request.getParameter("api_key");
        }

        // If no API key found, fall back to IP
        if (apiKey == null || apiKey.isEmpty()) {
            log.debug("No API key found, falling back to IP-based rate limiting");
            return resolveByIp(request);
        }

        // Use hash of API key to avoid storing sensitive data in Redis keys
        return "apikey:" + Integer.toHexString(apiKey.hashCode());
    }

    /**
     * Resolve key using custom expression
     * For simple cases, supports header and parameter access
     */
    private String resolveByCustom(HttpServletRequest request, String expression) {
        if (expression == null || expression.isEmpty()) {
            log.warn("Custom expression not provided, falling back to IP");
            return resolveByIp(request);
        }

        try {
            // Simple expression parsing for common cases
            if (expression.startsWith("header:")) {
                String headerName = expression.substring(7);
                String value = request.getHeader(headerName);
                return value != null ? "custom:" + value : resolveByIp(request);
            } else if (expression.startsWith("param:")) {
                String paramName = expression.substring(6);
                String value = request.getParameter(paramName);
                return value != null ? "custom:" + value : resolveByIp(request);
            } else {
                log.warn("Unsupported custom expression format: {}", expression);
                return resolveByIp(request);
            }
        } catch (Exception e) {
            log.error("Error resolving custom key expression: {}", expression, e);
            return resolveByIp(request);
        }
    }
}
