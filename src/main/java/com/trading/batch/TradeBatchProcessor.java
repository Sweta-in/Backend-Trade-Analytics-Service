package com.trading.batch;

import com.trading.dto.TradeRequest;
import com.trading.model.Trade;
import com.trading.service.ReconciliationService;
import com.trading.service.TradeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * High-Volume Trade Batch Processor.
 *
 * Simulates processing large datasets using Java ExecutorService.
 *
 * Architecture:
 *  1. Generate N synthetic trade requests
 *  2. Partition into chunks of configurable size
 *  3. Submit each chunk to a fixed thread pool for parallel processing
 *  4. Collect results and run reconciliation after all chunks complete
 *
 * Optimization:
 *  - ThreadPool prevents thread-explosion by bounding concurrency
 *  - CountDownLatch coordinates completion without busy-waiting
 *  - Chunk-level @Transactional in TradeService allows Hibernate batch inserts
 *  - AtomicInteger provides lock-free success/failure counting
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TradeBatchProcessor {

    private final TradeService           tradeService;
    private final ReconciliationService  reconciliationService;

    @Value("${batch.thread-pool-size:10}")
    private int threadPoolSize;

    @Value("${batch.chunk-size:500}")
    private int chunkSize;

    @Value("${batch.trades-to-generate:5000}")
    private int tradesToGenerate;

    private static final String[] INSTRUMENT_IDS = {
        "INS001", "INS002", "INS003", "INS004", "INS005",
        "INS006", "INS007", "INS008", "INS009", "INS010", "INS011", "INS012"
    };

    private static final String[] TRADER_IDS = {
        "TRADER_ALPHA", "TRADER_BETA", "TRADER_GAMMA", "TRADER_DELTA",
        "TRADER_EPSILON", "TRADER_ZETA", "TRADER_ETA", "TRADER_THETA"
    };

    /**
     * Entry point for the batch job.
     * @param tradeCount override the default count, or -1 to use config value
     * @return BatchResult summary of the run
     */
    public BatchResult runBatch(int tradeCount) throws InterruptedException {
        int count = tradeCount > 0 ? tradeCount : tradesToGenerate;
        log.info("=== BATCH JOB STARTING === threads={}, chunkSize={}, totalTrades={}",
                threadPoolSize, chunkSize, count);

        long startMs = System.currentTimeMillis();

        // Step 1: Generate synthetic trade requests
        List<TradeRequest> allRequests = generateSyntheticTrades(count);

        // Step 2: Partition into chunks
        List<List<TradeRequest>> chunks = partition(allRequests, chunkSize);
        log.info("Partitioned {} trades into {} chunks of ~{}", count, chunks.size(), chunkSize);

        // Step 3: Execute chunks in parallel using a fixed thread pool
        ExecutorService executor = Executors.newFixedThreadPool(threadPoolSize,
                new NamedThreadFactory("batch-worker"));

        AtomicInteger successCount  = new AtomicInteger(0);
        AtomicInteger failureCount  = new AtomicInteger(0);
        CountDownLatch latch        = new CountDownLatch(chunks.size());
        List<Future<Integer>> futures = new ArrayList<>();

        for (List<TradeRequest> chunk : chunks) {
            Future<Integer> future = executor.submit(() -> {
                try {
                    // Each chunk is processed in a single transaction (batch insert)
                    List<?> responses = tradeService.ingestBatch(chunk);
                    int persisted = responses.size();
                    int rejected  = chunk.size() - persisted;
                    successCount.addAndGet(persisted);
                    failureCount.addAndGet(rejected);
                    log.debug("Chunk processed: {}/{} trades persisted by thread {}",
                            persisted, chunk.size(), Thread.currentThread().getName());
                    return persisted;
                } catch (Exception e) {
                    log.error("Chunk processing failed: {}", e.getMessage(), e);
                    failureCount.addAndGet(chunk.size());
                    return 0;
                } finally {
                    latch.countDown();
                }
            });
            futures.add(future);
        }

        // Step 4: Wait for all chunks to complete (blocking)
        boolean completed = latch.await(5, TimeUnit.MINUTES);
        executor.shutdown();

        if (!completed) {
            log.warn("Batch job timed out after 5 minutes - some chunks may not have completed");
        }

        long elapsedMs = System.currentTimeMillis() - startMs;
        log.info("=== BATCH INGESTION COMPLETE === success={}, failures={}, elapsed={}ms",
                successCount.get(), failureCount.get(), elapsedMs);

        // Step 5: Run reconciliation on newly ingested trades
        log.info("Starting post-batch reconciliation...");
        reconciliationService.runReconciliation();
        log.info("Post-batch reconciliation complete");

        long totalMs = System.currentTimeMillis() - startMs;
        return new BatchResult(count, successCount.get(), failureCount.get(), totalMs, chunks.size());
    }

    /**
     * Generate realistic synthetic trade data for simulation.
     * Uses Random seeded with current time for variety.
     */
    private List<TradeRequest> generateSyntheticTrades(int count) {
        Random rnd = new Random();
        List<TradeRequest> requests = new ArrayList<>(count);
        LocalDateTime base = LocalDateTime.now().minusDays(30);

        for (int i = 0; i < count; i++) {
            String instrumentId = INSTRUMENT_IDS[rnd.nextInt(INSTRUMENT_IDS.length)];
            String traderId     = TRADER_IDS[rnd.nextInt(TRADER_IDS.length)];
            Trade.TradeType type = rnd.nextBoolean() ? Trade.TradeType.BUY : Trade.TradeType.SELL;

            // Simulate realistic price range per instrument category
            double basePrice = 50 + rnd.nextDouble() * 950; // $50–$1000
            BigDecimal price = BigDecimal.valueOf(basePrice).setScale(4, RoundingMode.HALF_UP);
            int quantity     = 10 + rnd.nextInt(9991); // 10-10000 shares

            // Random timestamp within last 30 days
            LocalDateTime ts = base.plusMinutes(rnd.nextInt(43200)); // 30 days in minutes

            requests.add(TradeRequest.builder()
                    .instrumentId(instrumentId)
                    .price(price)
                    .quantity(quantity)
                    .tradeType(type)
                    .timestamp(ts)
                    .traderId(traderId)
                    .build());
        }

        log.debug("Generated {} synthetic trade requests", requests.size());
        return requests;
    }

    /** Partition a list into sublists of given size */
    private <T> List<List<T>> partition(List<T> list, int size) {
        List<List<T>> parts = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            parts.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return parts;
    }

    /** Custom ThreadFactory to give workers meaningful names in thread dumps */
    private static final class NamedThreadFactory implements ThreadFactory {
        private final String       prefix;
        private final AtomicInteger counter = new AtomicInteger(0);

        NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, prefix + "-" + counter.incrementAndGet());
            t.setDaemon(true);
            return t;
        }
    }

    /** Immutable result summary of a batch run */
    public record BatchResult(
            int requested,
            int succeeded,
            int failed,
            long elapsedMs,
            int chunksProcessed
    ) {
        public double throughputPerSecond() {
            return elapsedMs > 0 ? (succeeded * 1000.0) / elapsedMs : 0;
        }
    }
}
