package com.trading.repository;

import com.trading.model.ReconciliationResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * Repository for ReconciliationResult entities.
 */
@Repository
public interface ReconciliationResultRepository extends JpaRepository<ReconciliationResult, Long> {

    List<ReconciliationResult> findByTradeId(String tradeId);

    List<ReconciliationResult> findByStatus(ReconciliationResult.ReconciliationStatus status);

    /**
     * Summary: count results grouped by status.
     * Used for the reconciliation summary report endpoint.
     */
    @Query("""
        SELECT r.status AS status, COUNT(r) AS count
        FROM ReconciliationResult r
        GROUP BY r.status
    """)
    List<Map<String, Object>> countByStatusGrouped();

    /** Latest reconciliation result for a specific trade */
    @Query("""
        SELECT r FROM ReconciliationResult r
        WHERE r.tradeId = :tradeId
        ORDER BY r.reconciledAt DESC
        LIMIT 1
    """)
    ReconciliationResult findLatestByTradeId(@Param("tradeId") String tradeId);

    /** Fetch all mismatches for reporting */
    @Query("SELECT r FROM ReconciliationResult r WHERE r.status != 'MATCHED' ORDER BY r.reconciledAt DESC")
    List<ReconciliationResult> findAllMismatches();
}
