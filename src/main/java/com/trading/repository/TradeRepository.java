package com.trading.repository;

import com.trading.model.Trade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for Trade entities.
 * Uses optimized JPQL queries that leverage composite indexes.
 */
@Repository
public interface TradeRepository extends JpaRepository<Trade, String> {

    /** Fetch all trades for a given instrument (uses idx_trades_instrument_id) */
    List<Trade> findByInstrument_InstrumentIdOrderByTimestampDesc(String instrumentId);

    /** Fetch all trades for a given trader (uses idx_trades_trader_id) */
    List<Trade> findByTraderIdOrderByTimestampDesc(String traderId);

    /** Fetch all trades of a given type (BUY/SELL) */
    List<Trade> findByTradeType(Trade.TradeType tradeType);

    /** Fetch trades by status */
    List<Trade> findByStatus(Trade.TradeStatus status);

    /**
     * P&L query: fetch trades for an instrument grouped by type.
     * Leverages idx_trades_instrument_type_ts composite index.
     * Returns all trades for an instrument so the service layer can
     * compute P&L with matched buy/sell pairs.
     */
    @Query("""
        SELECT t FROM Trade t
        WHERE t.instrument.instrumentId = :instrumentId
        AND t.tradeType = :tradeType
        ORDER BY t.timestamp ASC
    """)
    List<Trade> findByInstrumentIdAndTradeType(
            @Param("instrumentId") String instrumentId,
            @Param("tradeType") Trade.TradeType tradeType);

    /**
     * Count trades within a time window (useful for monitoring).
     */
    @Query("SELECT COUNT(t) FROM Trade t WHERE t.timestamp BETWEEN :from AND :to")
    long countByTimestampBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * Batch status update – used by the reconciliation engine.
     * Performs a single UPDATE rather than N individual saves (optimization).
     */
    @Modifying
    @Query("UPDATE Trade t SET t.status = :status WHERE t.tradeId IN :ids")
    int bulkUpdateStatus(@Param("ids") List<String> ids,
                         @Param("status") Trade.TradeStatus status);
}
