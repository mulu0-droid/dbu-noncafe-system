package com.dbu.noncafe.config;

import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class AsyncConfig {

    /**
     * Runs the OTP work (Registrar lookup, code creation, email) AFTER the HTTP answer has been sent.
     * That makes the answer to /auth/start identical in content AND timing for every student ID.
     * Bounded on purpose: when full, requests are refused for everyone alike (HTTP 429), never per ID.
     */
    @Bean(name = "otpExecutor", destroyMethod = "shutdown")
    ThreadPoolTaskExecutor otpExecutor() {
        ThreadPoolTaskExecutor e = new ThreadPoolTaskExecutor();
        e.setCorePoolSize(4);
        e.setMaxPoolSize(8);
        e.setQueueCapacity(200);
        e.setThreadNamePrefix("otp-");
        e.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        e.setWaitForTasksToCompleteOnShutdown(true);
        e.setAwaitTerminationSeconds(10);
        return e;
    }
}
