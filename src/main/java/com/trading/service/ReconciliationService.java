package com.trading.service;

import com.trading.dto.ReconciliationReport;
import com.trading.model.ReconciliationResult;
import com.trading.model.Trade;
import com.trading.repository.ReconciliationResultRepository;
import com.trading.repository.TradeRepository;
import com.trading.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Trade Reconciliation Engine.
 *
 * Performs three checks on every trade:
 *  1) MISSING  – trade references a non-existent instrument
 *  2) MISMATCH – trade data fails logical consistency rules
 *  3) MATCHED  – all checks pass
 *
 * Results are persisted to reconciliation_results and aggregated into a report.
 *
 * Optimization:
 *  - Loads all trades with a single JOIN fetch to avoid N+1 queries.
 *  - Batch-saves results via saveAll (leverages Hibernate batch_size=50).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReconciliationService {

    private final TradeRepository                 tradeRepository;
    private final InstrumentRepository            instrumentRepository;
    private final ReconciliationResultRepository  reconRepository;

    /**
     * Run a full reconciliation across all ACCEPTED trades.
     * This is idempotent: running multiple times produces additive result records.
     */
    @Transactional
    public ReconciliationReport runReconciliation() {
        log.info("Reconciliation started at {}", LocalDateTime.now());

        // Fetch all accepted trades (uses idx_trades_status index)
        List<Trade> trades = tradeRepository.findByStatus(Trade.TradeStatus.ACCEPTED);
        log.info("Reconciling {} accepted trades", trades.size());

        List<ReconciliationResult> results = new ArrayList<>();

        for (Trade trade : trades) {
            ReconciliationResult result = reconcileTrade(trade);
            results.add(result);
        }

        // Batch save all reconciliation results (Hibernate batch insert)
        List<ReconciliationResult> saved = reconRepository.saveAll(results);

        // Bulk update trade status to RECONCILED for matched trades
        List<String> matchedIds = saved.stream()
                .filter(r -> r.getStatus() == ReconciliationResult.ReconciliationStatus.MATCHED)
                .map(ReconciliationResult::getTradeId)
                .toList();
        if (!matchedIds.isEmpty()) {
            tradeRepository.bulkUpdateStatus(matchedIds, Trade.TradeStatus.RECONCILED);
            log.info("{} trades marked as RECONCILED", matchedIds.size());
        }

        log.info("Reconciliation complete: {} results generated", saved.size());
        return buildReport(saved);
    }

    /**
     * Generate the current reconciliation report without re-running reconciliation.
     */
    @Transactional(readOnly = true)
    public ReconciliationReport getReport() {
        List<ReconciliationResult> all = reconRepository.findAll();
        return buildReport(all);
    }

    /**
     * Reconcile a single trade.
     * Checks in priority order: MISSING → MISMATCH → MATCHED
     */
    private ReconciliationResult reconcileTrade(Trade trade) {
        String tradeId = trade.getTradeId();

        try {
            // Check 1: Instrument exists in reference data
            boolean instrumentExists = instrumentRepository.existsById(
                    trade.getInstrument().getInstrumentId());
            if (!instrumentExists) {
                log.error("Reconciliation MISSING: tradeId={}, instrumentId={}",
                        tradeId, trade.getInstrument().getInstrumentId());
                return buildResult(tradeId, ReconciliationResult.ReconciliationStatus.MISSING,
                        "Instrument not found in reference data: " + trade.getInstrument().getInstrumentId());
            }

            // Check 2: Data consistency rules
            // 2a) Price must be positive
            if (trade.getPrice() == null || trade.getPrice().signum() <= 0) {
                log.warn("Reconciliation MISMATCH: tradeId={} has non-positive price", tradeId);
                return buildResult(tradeId, ReconciliationResult.ReconciliationStatus.MISMATCH,
                        "Trade has non-positive price: " + trade.getPrice());
            }

            // 2b) Quantity must be positive
            if (trade.getQuantity() == null || trade.getQuantity() <= 0) {
                log.warn("Reconciliation MISMATCH: tradeId={} has non-positive quantity", tradeId);
                return buildResult(tradeId, ReconciliationResult.ReconciliationStatus.MISMATCH,
                        "Trade has non-positive quantity: " + trade.getQuantity());
            }

            // 2c) Trader ID must not be blank
            if (trade.getTraderId() == null || trade.getTraderId().isBlank()) {
                log.warn("Reconciliation MISMATCH: tradeId={} missing traderId", tradeId);
                return buildResult(tradeId, ReconciliationResult.ReconciliationStatus.MISMATCH,
                        "Trade is missing traderId");
            }

            // 2d) Timestamp must not be in the future (beyond 5-minute skew)
            if (trade.getTimestamp().isAfter(LocalDateTime.now().plusMinutes(5))) {
                log.warn("Reconciliation MISMATCH: tradeId={} has future timestamp", tradeId);
                return buildResult(tradeId, ReconciliationResult.ReconciliationStatus.MISMATCH,
                        "Trade timestamp is in the future: " + trade.getTimestamp());
            }

            // All checks passed
            log.debug("Reconciliation MATCHED: tradeId={}", tradeId);
            return buildResult(tradeId, ReconciliationResult.ReconciliationStatus.MATCHED,
                    "All checks passed. Trade data is consistent.");

        } catch (Exception ex) {
            log.error("Reconciliation ERROR: tradeId={}, error={}", tradeId, ex.getMessage(), ex);
            return buildResult(tradeId, ReconciliationResult.ReconciliationStatus.ERROR,
                    "Unexpected error during reconciliation: " + ex.getMessage());
        }
    }

    private ReconciliationResult buildResult(String tradeId,
                                             ReconciliationResult.ReconciliationStatus status,
                                             String message) {
        return ReconciliationResult.builder()
                .tradeId(tradeId)
                .status(status)
                .message(message)
                .build();
    }

    private ReconciliationReport buildReport(List<ReconciliationResult> results) {
        Map<ReconciliationResult.ReconciliationStatus, Long> counts = results.stream()
                .collect(Collectors.groupingBy(ReconciliationResult::getStatus, Collectors.counting()));

        List<ReconciliationReport.ReconciliationResultDto> dtos = results.stream()
                .map(ReconciliationReport.ReconciliationResultDto::from)
                .toList();

        Map<String, Long> summary = counts.entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey().name(), Map.Entry::getValue));

        return ReconciliationReport.builder()
                .generatedAt(LocalDateTime.now())
                .totalReconciled((long) results.size())
                .matched(counts.getOrDefault(ReconciliationResult.ReconciliationStatus.MATCHED, 0L))
                .mismatches(counts.getOrDefault(ReconciliationResult.ReconciliationStatus.MISMATCH, 0L))
                .missing(counts.getOrDefault(ReconciliationResult.ReconciliationStatus.MISSING, 0L))
                .errors(counts.getOrDefault(ReconciliationResult.ReconciliationStatus.ERROR, 0L))
                .summary(summary)
                .results(dtos)
                .build();
    }
}
