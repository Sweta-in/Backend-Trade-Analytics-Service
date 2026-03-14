package com.trading.repository;

import com.trading.model.Instrument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Instrument reference data.
 */
@Repository
public interface InstrumentRepository extends JpaRepository<Instrument, String> {

    Optional<Instrument> findBySymbol(String symbol);

    List<Instrument> findByExchange(String exchange);

    List<Instrument> findBySector(String sector);

    boolean existsBySymbol(String symbol);
}
