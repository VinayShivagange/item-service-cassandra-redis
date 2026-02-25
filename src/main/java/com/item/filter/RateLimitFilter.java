package com.item.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.item.service.TokenBucketRateLimitService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Rate Limiting Filter - Executes before controller
 * Uses token bucket algorithm for rate limiting
 */
@Component
@Order(1) // Execute early in filter chain
@RequiredArgsConstructor
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {
    
    private final TokenBucketRateLimitService rateLimitService;
    private final ObjectMapper objectMapper;
    
    @Value("${rate-limit.enabled:true}")
    private boolean rateLimitEnabled;
    
    // Paths to exclude from rate limiting
    private static final String[] EXCLUDED_PATHS = {
        "/api/auth/token", // OAuth token endpoint
        "/api/auth/register", // Registration endpoint
        "/actuator/health" // Health check
    };
    
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        
        // Skip rate limiting if disabled or for excluded paths
        if (!rateLimitEnabled || isExcludedPath(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }
        
        // Get client identifier (user ID from OAuth token or IP address)
        String identifier = getClientIdentifier(request);
        
        // Check rate limit using token bucket
        TokenBucketRateLimitService.RateLimitResult result = rateLimitService.isAllowed(identifier);
        
        if (!result.isAllowed()) {
            log.warn("Rate limit exceeded for {}: {} remaining tokens", 
                identifier, result.getRemainingTokens());
            
            // Set response headers
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("X-RateLimit-Limit", String.valueOf(rateLimitService.getRemainingTokens(identifier) + result.getRemainingTokens()));
            response.setHeader("X-RateLimit-Remaining", String.valueOf(result.getRemainingTokens()));
            response.setHeader("Retry-After", "60"); // Retry after 60 seconds
            
            // Write error response
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Rate limit exceeded");
            errorResponse.put("message", "Too many requests. Please try again later.");
            errorResponse.put("remainingTokens", result.getRemainingTokens());
            errorResponse.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
            
            objectMapper.writeValue(response.getWriter(), errorResponse);
            return;
        }
        
        // Add rate limit headers to successful responses
        response.setHeader("X-RateLimit-Limit", String.valueOf(rateLimitService.getRemainingTokens(identifier) + result.getRemainingTokens()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.getRemainingTokens()));
        
        // Continue filter chain
        filterChain.doFilter(request, response);
    }
    
    /**
     * Get client identifier from OAuth token or IP address
     */
    private String getClientIdentifier(HttpServletRequest request) {
        // Try to get user ID from OAuth token
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() 
            && !"anonymousUser".equals(authentication.getPrincipal().toString())) {
            // Use authenticated user ID
            return authentication.getName(); // username/user ID
        }
        
        // Fallback to IP address
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return "ip:" + xForwardedFor.split(",")[0].trim();
        }
        
        String remoteAddr = request.getRemoteAddr();
        return "ip:" + (remoteAddr != null ? remoteAddr : "unknown");
    }
    
    /**
     * Check if path should be excluded from rate limiting
     */
    private boolean isExcludedPath(String path) {
        for (String excludedPath : EXCLUDED_PATHS) {
            if (path.startsWith(excludedPath)) {
                return true;
            }
        }
        return false;
    }
}
