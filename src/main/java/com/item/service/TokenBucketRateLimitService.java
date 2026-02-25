package com.item.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

/**
 * Token Bucket Rate Limiting Service using Redis
 * 
 * Token Bucket Algorithm:
 * - Bucket has maximum capacity (maxTokens)
 * - Tokens are added at a fixed rate (refillRate per refillPeriod)
 * - Each request consumes tokens (tokensPerRequest)
 * - Request is allowed if bucket has enough tokens
 */
@Service
@Slf4j
public class TokenBucketRateLimitService {
    
    private final RedisTemplate<String, String> redisTemplate;
    
    @Value("${rate-limit.max-tokens:100}")
    private int maxTokens;
    
    @Value("${rate-limit.refill-rate:100}")
    private int refillRate;
    
    @Value("${rate-limit.refill-period-seconds:60}")
    private long refillPeriodSeconds;
    
    @Value("${rate-limit.tokens-per-request:1}")
    private int tokensPerRequest;
    
    private static final String TOKEN_BUCKET_PREFIX = "token_bucket:";
    private static final String LAST_REFILL_PREFIX = "last_refill:";
    
    // Lua script for atomic token bucket operations
    private static final String TOKEN_BUCKET_SCRIPT = 
        "local bucketKey = KEYS[1] " +
        "local lastRefillKey = KEYS[2] " +
        "local maxTokens = tonumber(ARGV[1]) " +
        "local refillRate = tonumber(ARGV[2]) " +
        "local refillPeriod = tonumber(ARGV[3]) " +
        "local tokensPerRequest = tonumber(ARGV[4]) " +
        "local now = tonumber(ARGV[5]) " +
        " " +
        "local currentTokens = tonumber(redis.call('get', bucketKey) or maxTokens) " +
        "local lastRefill = tonumber(redis.call('get', lastRefillKey) or now) " +
        " " +
        "local timePassed = now - lastRefill " +
        "if timePassed >= refillPeriod then " +
        "    local tokensToAdd = math.floor(timePassed / refillPeriod) * refillRate " +
        "    currentTokens = math.min(maxTokens, currentTokens + tokensToAdd) " +
        "    lastRefill = now " +
        "end " +
        " " +
        "if currentTokens >= tokensPerRequest then " +
        "    currentTokens = currentTokens - tokensPerRequest " +
        "    redis.call('set', bucketKey, currentTokens) " +
        "    redis.call('set', lastRefillKey, lastRefill) " +
        "    redis.call('expire', bucketKey, refillPeriod * 2) " +
        "    redis.call('expire', lastRefillKey, refillPeriod * 2) " +
        "    return {1, currentTokens} " +
        "else " +
        "    redis.call('set', bucketKey, currentTokens) " +
        "    redis.call('set', lastRefillKey, lastRefill) " +
        "    redis.call('expire', bucketKey, refillPeriod * 2) " +
        "    redis.call('expire', lastRefillKey, refillPeriod * 2) " +
        "    return {0, currentTokens} " +
        "end";
    
    private final DefaultRedisScript<List> script = new DefaultRedisScript<>();
    
    public TokenBucketRateLimitService(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
        script.setScriptText(TOKEN_BUCKET_SCRIPT);
        script.setResultType(List.class);
    }
    
    /**
     * Check if request is allowed using token bucket algorithm
     * 
     * @param identifier Client identifier (user ID, IP address, etc.)
     * @return RateLimitResult with allowed status and remaining tokens
     */
    public RateLimitResult isAllowed(String identifier) {
        String bucketKey = TOKEN_BUCKET_PREFIX + identifier;
        String lastRefillKey = LAST_REFILL_PREFIX + identifier;
        
        long now = Instant.now().getEpochSecond();
        
        // Execute Lua script atomically
        @SuppressWarnings("unchecked")
        List<Long> result = redisTemplate.execute(
            script,
            Collections.singletonList(bucketKey),
            Collections.singletonList(lastRefillKey),
            String.valueOf(maxTokens),
            String.valueOf(refillRate),
            String.valueOf(refillPeriodSeconds),
            String.valueOf(tokensPerRequest),
            String.valueOf(now)
        );
        
        if (result == null || result.isEmpty()) {
            log.error("Token bucket script returned null for identifier: {}", identifier);
            return new RateLimitResult(false, 0);
        }
        
        boolean allowed = result.get(0) == 1;
        long remainingTokens = result.size() > 1 ? result.get(1) : 0;
        
        if (!allowed) {
            log.warn("Rate limit exceeded for {}: {} tokens remaining", identifier, remainingTokens);
        }
        
        return new RateLimitResult(allowed, remainingTokens);
    }
    
    /**
     * Get remaining tokens for an identifier
     */
    public long getRemainingTokens(String identifier) {
        String bucketKey = TOKEN_BUCKET_PREFIX + identifier;
        String value = redisTemplate.opsForValue().get(bucketKey);
        return value != null ? Long.parseLong(value) : maxTokens;
    }
    
    /**
     * Reset token bucket for an identifier
     */
    public void resetBucket(String identifier) {
        String bucketKey = TOKEN_BUCKET_PREFIX + identifier;
        String lastRefillKey = LAST_REFILL_PREFIX + identifier;
        
        redisTemplate.delete(bucketKey);
        redisTemplate.delete(lastRefillKey);
        
        log.info("Token bucket reset for: {}", identifier);
    }
    
    /**
     * Result of rate limit check
     */
    public static class RateLimitResult {
        private final boolean allowed;
        private final long remainingTokens;
        
        public RateLimitResult(boolean allowed, long remainingTokens) {
            this.allowed = allowed;
            this.remainingTokens = remainingTokens;
        }
        
        public boolean isAllowed() {
            return allowed;
        }
        
        public long getRemainingTokens() {
            return remainingTokens;
        }
    }
}
