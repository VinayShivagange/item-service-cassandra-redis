package com.item.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class RateLimitService {
    
    private final RedisTemplate<String, String> redisTemplate;
    
    @Value("${rate-limit.requests-per-minute:100}")
    private int requestsPerMinute;
    
    @Value("${rate-limit.requests-per-hour:1000}")
    private int requestsPerHour;
    
    @Value("${rate-limit.window-size-seconds:60}")
    private int windowSizeSeconds;
    
    private static final String RATE_LIMIT_PREFIX = "rate_limit:";
    private static final String RATE_LIMIT_HOUR_PREFIX = "rate_limit_hour:";
    
    /**
     * Check if request is allowed based on rate limit
     * 
     * @param identifier Client identifier (IP address, user ID, etc.)
     * @return true if request is allowed, false if rate limit exceeded
     */
    public boolean isAllowed(String identifier) {
        String minuteKey = RATE_LIMIT_PREFIX + identifier;
        String hourKey = RATE_LIMIT_HOUR_PREFIX + identifier;
        
        ValueOperations<String, String> ops = redisTemplate.opsForValue();
        
        // Check per-minute limit
        String minuteCountStr = ops.get(minuteKey);
        int minuteCount = minuteCountStr != null ? Integer.parseInt(minuteCountStr) : 0;
        
        if (minuteCount >= requestsPerMinute) {
            log.warn("Rate limit exceeded for {}: {} requests in current minute", identifier, minuteCount);
            return false;
        }
        
        // Check per-hour limit
        String hourCountStr = ops.get(hourKey);
        int hourCount = hourCountStr != null ? Integer.parseInt(hourCountStr) : 0;
        
        if (hourCount >= requestsPerHour) {
            log.warn("Rate limit exceeded for {}: {} requests in current hour", identifier, hourCount);
            return false;
        }
        
        // Increment counters
        if (minuteCount == 0) {
            ops.set(minuteKey, "1", windowSizeSeconds, TimeUnit.SECONDS);
        } else {
            ops.increment(minuteKey);
        }
        
        if (hourCount == 0) {
            ops.set(hourKey, "1", 3600, TimeUnit.SECONDS); // 1 hour
        } else {
            ops.increment(hourKey);
        }
        
        return true;
    }
    
    /**
     * Get remaining requests for the current window
     */
    public int getRemainingRequests(String identifier) {
        String minuteKey = RATE_LIMIT_PREFIX + identifier;
        ValueOperations<String, String> ops = redisTemplate.opsForValue();
        
        String countStr = ops.get(minuteKey);
        int currentCount = countStr != null ? Integer.parseInt(countStr) : 0;
        
        return Math.max(0, requestsPerMinute - currentCount);
    }
    
    /**
     * Reset rate limit for an identifier (for testing/admin purposes)
     */
    public void resetRateLimit(String identifier) {
        String minuteKey = RATE_LIMIT_PREFIX + identifier;
        String hourKey = RATE_LIMIT_HOUR_PREFIX + identifier;
        
        redisTemplate.delete(minuteKey);
        redisTemplate.delete(hourKey);
        
        log.info("Rate limit reset for: {}", identifier);
    }
}
