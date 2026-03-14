package com.trading.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Application-level configuration beans.
 *
 * 1. Custom ObjectMapper: handles Java 8+ Date/Time serialization
 * 2. Async thread pool executor: backs @Async annotated methods
 *
 * Optimization: ThreadPoolTaskExecutor is pre-warmed (corePoolSize=5)
 * to avoid cold-start overhead on the first async invocation.
 */
@Configuration
public class AppConfig {

    /**
     * Jackson ObjectMapper that properly serializes LocalDateTime as ISO-8601 strings.
     * Without this, dates serialize as timestamp arrays by default.
     */
    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    /**
     * Thread pool for @Async annotated methods.
     * Separate from the batch processor pool so async service calls
     * don't starve batch processing threads.
     */
    @Bean(name = "asyncExecutor")
    public Executor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(20);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("async-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}
