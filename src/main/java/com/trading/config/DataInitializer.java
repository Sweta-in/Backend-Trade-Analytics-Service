package com.trading.config;

import com.trading.model.Instrument;
import com.trading.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Seeds the database with sample instrument data on startup.
 *
 * This runner executes AFTER the schema.sql runs (which already inserts instruments),
 * so this is a safety net for when schema.sql is not run (e.g., test profile).
 *
 * Not active in 'test' profile to avoid conflicts with H2 tests.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class DataInitializer {

    private final InstrumentRepository instrumentRepository;

    @Bean
    @Profile("!test") // Don't run during unit tests
    public CommandLineRunner seedData() {
        return args -> {
            long count = instrumentRepository.count();
            if (count > 0) {
                log.info("Database already seeded with {} instruments. Skipping seed.", count);
                return;
            }

            log.info("Seeding reference data: instruments...");

            String[][] seed = {
                {"INS001", "AAPL",  "NASDAQ", "Technology",   "USD"},
                {"INS002", "GOOGL", "NASDAQ", "Technology",   "USD"},
                {"INS003", "MSFT",  "NASDAQ", "Technology",   "USD"},
                {"INS004", "JPM",   "NYSE",   "Financials",   "USD"},
                {"INS005", "BAC",   "NYSE",   "Financials",   "USD"},
                {"INS006", "GS",    "NYSE",   "Financials",   "USD"},
                {"INS007", "XOM",   "NYSE",   "Energy",       "USD"},
                {"INS008", "CVX",   "NYSE",   "Energy",       "USD"},
                {"INS009", "JNJ",   "NYSE",   "Healthcare",   "USD"},
                {"INS010", "PFE",   "NYSE",   "Healthcare",   "USD"},
                {"INS011", "TSLA",  "NASDAQ", "Automotive",   "USD"},
                {"INS012", "AMZN",  "NASDAQ", "ConsumerDisc", "USD"}
            };

            for (String[] row : seed) {
                if (!instrumentRepository.existsById(row[0])) {
                    instrumentRepository.save(Instrument.builder()
                            .instrumentId(row[0])
                            .symbol(row[1])
                            .exchange(row[2])
                            .sector(row[3])
                            .currency(row[4])
                            .build());
                }
            }

            log.info("Reference data seeded: {} instruments ready", instrumentRepository.count());
        };
    }
}
