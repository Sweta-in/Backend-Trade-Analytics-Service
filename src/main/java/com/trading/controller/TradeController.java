package com.trading.controller;

import com.trading.dto.TradeRequest;
import com.trading.dto.TradeResponse;
import com.trading.service.TradeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for trade ingestion and query operations.
 *
 * Endpoints:
 *  POST /api/trades          → ingest a single trade
 *  GET  /api/trades          → list all trades
 *  GET  /api/trades/{id}     → get trade by ID
 *  GET  /api/trades/trader/{traderId}      → trades by trader
 *  GET  /api/trades/instrument/{instrId}   → trades by instrument
 */
@Slf4j
@RestController
@RequestMapping("/api/trades")
@RequiredArgsConstructor
public class TradeController {

    private final TradeService tradeService;

    /**
     * POST /api/trades
     * Ingest a single trade. Returns 201 on success, 422 on business-rule failure.
     */
    @PostMapping
    public ResponseEntity<TradeResponse> ingestTrade(@Valid @RequestBody TradeRequest request) {
        log.info("POST /api/trades: instrumentId={}, type={}, traderId={}",
                request.getInstrumentId(), request.getTradeType(), request.getTraderId());
        TradeResponse response = tradeService.ingestTrade(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * GET /api/trades
     * Returns all trades in the system.
     */
    @GetMapping
    public ResponseEntity<List<TradeResponse>> getAllTrades() {
        return ResponseEntity.ok(tradeService.getAllTrades());
    }

    /**
     * GET /api/trades/{tradeId}
     * Returns a specific trade by its UUID.
     */
    @GetMapping("/{tradeId}")
    public ResponseEntity<TradeResponse> getTrade(@PathVariable String tradeId) {
        return ResponseEntity.ok(tradeService.getTrade(tradeId));
    }

    /**
     * GET /api/trades/trader/{traderId}
     * Returns all trades for a specific trader.
     */
    @GetMapping("/trader/{traderId}")
    public ResponseEntity<List<TradeResponse>> getByTrader(@PathVariable String traderId) {
        return ResponseEntity.ok(tradeService.getTradesByTrader(traderId));
    }

    /**
     * GET /api/trades/instrument/{instrumentId}
     * Returns all trades for a specific instrument.
     */
    @GetMapping("/instrument/{instrumentId}")
    public ResponseEntity<List<TradeResponse>> getByInstrument(@PathVariable String instrumentId) {
        return ResponseEntity.ok(tradeService.getTradesByInstrument(instrumentId));
    }

    /**
     * GET /api/trades/stats
     * Quick summary statistics.
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> stats() {
        return ResponseEntity.ok(Map.of(
                "totalTrades", tradeService.countTrades(),
                "timestamp", java.time.LocalDateTime.now().toString()
        ));
    }
}
