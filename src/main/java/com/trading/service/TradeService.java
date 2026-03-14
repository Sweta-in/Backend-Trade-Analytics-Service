package com.trading.service;

import com.trading.dto.TradeEvent;
import com.trading.dto.TradeRequest;
import com.trading.dto.TradeResponse;
import com.trading.exception.TradeValidationException;
import com.trading.model.Instrument;
import com.trading.model.Trade;
import com.trading.repository.InstrumentRepository;
import com.trading.repository.TradeRepository;
import com.trading.util.ValidationUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Core trade ingestion service.
 *
 * Responsibilities:
 *  1) Validate incoming trade requests (business-rule layer)
 *  2) Persist valid trades to the database
 *  3) Reject invalid trades with detailed error messages
 *
 * Optimization: @Transactional with readOnly=true on reads avoids
 * write-lock overhead and can leverage read replicas.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TradeService {

    /** WebSocket STOMP broker template – used to broadcast events to subscribers. */
    private static final String TRADE_TOPIC = "/topic/trades";

    private final TradeRepository         tradeRepository;
    private final InstrumentRepository    instrumentRepository;
    private final ValidationUtils         validationUtils;
    private final SimpMessagingTemplate   messagingTemplate;

    /**
     * Ingest a single trade.
     * Validates → maps → persists → returns response.
     */
    @Transactional
    public TradeResponse ingestTrade(TradeRequest request) {
        log.info("Trade ingestion started: instrumentId={}, tradeType={}, traderId={}",
                request.getInstrumentId(), request.getTradeType(), request.getTraderId());

        // 1. Resolve instrument from reference data
        Instrument instrument = instrumentRepository.findById(request.getInstrumentId())
                .orElse(null); // null handled by ValidationUtils

        // 2. Business-rule validation
        List<String> errors = validationUtils.validateTradeRequest(request, instrument);
        if (!errors.isEmpty()) {
            log.warn("Trade rejected: instrumentId={}, errors={}", request.getInstrumentId(), errors);
            throw new TradeValidationException("Trade validation failed", errors);
        }

        // 3. Build the trade entity
        Trade trade = Trade.builder()
                .tradeId(UUID.randomUUID().toString())
                .instrument(instrument)
                .price(request.getPrice())
                .quantity(request.getQuantity())
                .tradeType(request.getTradeType())
                .timestamp(request.getTimestamp())
                .traderId(request.getTraderId())
                .status(Trade.TradeStatus.ACCEPTED)
                .build();

        // 4. Persist (within @Transactional – rolled back on any exception)
        Trade saved = tradeRepository.save(trade);

        log.info("Trade successfully ingested: tradeId={}, instrumentId={}, type={}, price={}, qty={}",
                saved.getTradeId(), saved.getInstrument().getInstrumentId(),
                saved.getTradeType(), saved.getPrice(), saved.getQuantity());

        // 5. Broadcast real-time event via WebSocket → /topic/trades
        broadcastTradeEvent(saved);

        return TradeResponse.from(saved);
    }

    /**
     * Batch ingestion used by the high-volume batch processor.
     * Saves all trades in a single transaction (batch inserts enabled via Hibernate config).
     */
    @Transactional
    public List<TradeResponse> ingestBatch(List<TradeRequest> requests) {
        log.info("Batch ingestion: {} trades", requests.size());

        List<Trade> valid = requests.stream()
                .map(req -> {
                    Instrument instr = instrumentRepository
                            .findById(req.getInstrumentId())
                            .orElse(null);
                    List<String> errs = validationUtils.validateTradeRequest(req, instr);
                    if (!errs.isEmpty()) {
                        log.warn("Batch: rejected trade for instr={}: {}", req.getInstrumentId(), errs);
                        return null;
                    }
                    return Trade.builder()
                            .tradeId(UUID.randomUUID().toString())
                            .instrument(instr)
                            .price(req.getPrice())
                            .quantity(req.getQuantity())
                            .tradeType(req.getTradeType())
                            .timestamp(req.getTimestamp())
                            .traderId(req.getTraderId())
                            .status(Trade.TradeStatus.ACCEPTED)
                            .build();
                })
                .filter(t -> t != null)
                .toList();

        // saveAll leverages Hibernate batch inserts (jdbc.batch_size=50)
        List<Trade> saved = tradeRepository.saveAll(valid);
        log.info("Batch ingestion complete: {}/{} trades persisted", saved.size(), requests.size());

        return saved.stream().map(TradeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<TradeResponse> getAllTrades() {
        return tradeRepository.findAll()
                .stream()
                .map(TradeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TradeResponse getTrade(String tradeId) {
        Trade trade = tradeRepository.findById(tradeId)
                .orElseThrow(() -> new NoSuchElementException("Trade not found: " + tradeId));
        return TradeResponse.from(trade);
    }

    @Transactional(readOnly = true)
    public List<TradeResponse> getTradesByTrader(String traderId) {
        return tradeRepository.findByTraderIdOrderByTimestampDesc(traderId)
                .stream()
                .map(TradeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TradeResponse> getTradesByInstrument(String instrumentId) {
        return tradeRepository.findByInstrument_InstrumentIdOrderByTimestampDesc(instrumentId)
                .stream()
                .map(TradeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countTrades() {
        return tradeRepository.count();
    }

    @Transactional(readOnly = true)
    public long countTradesInWindow(LocalDateTime from, LocalDateTime to) {
        return tradeRepository.countByTimestampBetween(from, to);
    }

    // ------------------------------------------------------------------ //
    // WebSocket broadcast helpers                                          //
    // ------------------------------------------------------------------ //

    /**
     * Converts a persisted Trade into a {@link TradeEvent} and broadcasts it
     * to all WebSocket clients subscribed to {@value TRADE_TOPIC}.
     *
     * <p>Called only from {@link #ingestTrade} – single-trade path –
     * because batch trades are processed offline and may not warrant
     * per-trade real-time delivery at high volume.
     *
     * @param trade the freshly persisted trade entity
     */
    private void broadcastTradeEvent(Trade trade) {
        TradeEvent event = TradeEvent.fromTrade(trade);
        log.info("[WS] Broadcasting TradeEvent to {}: tradeId={}, type={}, instrument={}, price={}",
                TRADE_TOPIC,
                event.getTradeId(),
                event.getTradeType(),
                event.getInstrumentId(),
                event.getPrice());
        messagingTemplate.convertAndSend(TRADE_TOPIC, event);
    }
}
