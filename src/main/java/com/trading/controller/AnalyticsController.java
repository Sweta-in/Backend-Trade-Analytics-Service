package com.trading.controller;

import com.trading.dto.PnlResponse;
import com.trading.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * REST controller for P&L analytics.
 *
 * Endpoints:
 *  GET /api/analytics/pnl/{tradeId}              → P&L for a specific trade
 *  GET /api/analytics/pnl/instrument/{instrId}   → Net P&L for an instrument
 */
@Slf4j
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    /**
     * GET /api/analytics/pnl/{tradeId}
     * Calculate P&L for a specific trade using FIFO matching.
     */
    @GetMapping("/pnl/{tradeId}")
    public ResponseEntity<PnlResponse> getPnlForTrade(@PathVariable String tradeId) {
        log.info("GET /api/analytics/pnl/{}", tradeId);
        PnlResponse pnl = analyticsService.calculatePnlForTrade(tradeId);
        return ResponseEntity.ok(pnl);
    }

    /**
     * GET /api/analytics/pnl/instrument/{instrumentId}
     * Returns net P&L across all trades for a given instrument.
     */
    @GetMapping("/pnl/instrument/{instrumentId}")
    public ResponseEntity<Map<String, Object>> getNetPnlByInstrument(@PathVariable String instrumentId) {
        log.info("GET /api/analytics/pnl/instrument/{}", instrumentId);
        BigDecimal netPnl = analyticsService.calculateNetPnlByInstrument(instrumentId);
        return ResponseEntity.ok(Map.of(
                "instrumentId", instrumentId,
                "netPnl", netPnl,
                "currency", "USD",
                "calculatedAt", java.time.LocalDateTime.now().toString()
        ));
    }
}
