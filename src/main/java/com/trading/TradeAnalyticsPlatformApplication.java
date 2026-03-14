package com.trading;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Post-Trade Analytics and Reconciliation Platform
 * Spring Boot entry point.
 */
@SpringBootApplication
@EnableAsync
public class TradeAnalyticsPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeAnalyticsPlatformApplication.class, args);
    }
}
