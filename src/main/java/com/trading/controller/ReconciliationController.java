package com.trading.controller;

import com.trading.batch.TradeBatchProcessor;
import com.trading.dto.ReconciliationReport;
import com.trading.service.ReconciliationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for reconciliation and batch processing.
 *
 * Endpoints:
 *  GET  /api/reconciliation/report   → view current reconciliation report
 *  POST /api/reconciliation/run      → trigger a fresh reconciliation run
 *  POST /api/batch/run               → trigger high-volume batch job
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ReconciliationController {

    private final ReconciliationService reconciliationService;
    private final TradeBatchProcessor   batchProcessor;

    /**
     * GET /api/reconciliation/report
     * Returns the latest reconciliation report from stored results.
     */
    @GetMapping("/api/reconciliation/report")
    public ResponseEntity<ReconciliationReport> getReport() {
        log.info("GET /api/reconciliation/report");
        return ResponseEntity.ok(reconciliationService.getReport());
    }

    /**
     * POST /api/reconciliation/run
     * Runs a fresh reconciliation pass over all ACCEPTED trades.
     */
    @PostMapping("/api/reconciliation/run")
    public ResponseEntity<ReconciliationReport> runReconciliation() {
        log.info("POST /api/reconciliation/run - starting reconciliation");
        ReconciliationReport report = reconciliationService.runReconciliation();
        log.info("Reconciliation complete: matched={}, mismatches={}, missing={}",
                report.getMatched(), report.getMismatches(), report.getMissing());
        return ResponseEntity.ok(report);
    }

    /**
     * POST /api/batch/run?count=N
     * Triggers the high-volume batch job for N trades (default from config).
     */
    @PostMapping("/api/batch/run")
    public ResponseEntity<Map<String, Object>> runBatch(
            @RequestParam(defaultValue = "-1") int count) {
        log.info("POST /api/batch/run: count={}", count);
        try {
            TradeBatchProcessor.BatchResult result = batchProcessor.runBatch(count);
            return ResponseEntity.ok(Map.of(
                    "status",                "COMPLETE",
                    "requested",             result.requested(),
                    "succeeded",             result.succeeded(),
                    "failed",                result.failed(),
                    "chunksProcessed",       result.chunksProcessed(),
                    "elapsedMs",             result.elapsedMs(),
                    "throughputPerSecond",   String.format("%.1f", result.throughputPerSecond())
            ));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ResponseEntity.internalServerError()
                    .body(Map.of("status", "INTERRUPTED", "error", e.getMessage()));
        }
    }
}
