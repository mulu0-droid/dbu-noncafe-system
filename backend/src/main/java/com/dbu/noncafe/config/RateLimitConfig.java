package com.dbu.noncafe.config;

import com.dbu.noncafe.security.InMemoryRateLimiter;
import com.dbu.noncafe.security.RateLimiter;
import com.dbu.noncafe.security.RedisRateLimiter;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class RateLimitConfig {
    @Bean
    RateLimiter rateLimiter(AppProperties props, Clock clock, ObjectProvider<StringRedisTemplate> redis) {
        InMemoryRateLimiter local = new InMemoryRateLimiter(clock);
        if (props.redis().enabled()) {
            return new RedisRateLimiter(redis.getObject(), local);
        }
        return local;
    }
}
