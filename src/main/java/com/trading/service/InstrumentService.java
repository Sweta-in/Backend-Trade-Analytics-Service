package com.trading.service;

import com.trading.model.Instrument;
import com.trading.repository.InstrumentRepository;
import com.trading.util.ValidationUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * Service for managing instrument reference data.
 * Instruments must be registered before trades can reference them.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InstrumentService {

    private final InstrumentRepository instrumentRepository;
    private final ValidationUtils      validationUtils;

    @Transactional
    public Instrument createInstrument(Instrument instrument) {
        List<String> errors = validationUtils.validateInstrument(instrument);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Invalid instrument: " + errors);
        }

        if (instrumentRepository.existsBySymbol(instrument.getSymbol())) {
            throw new IllegalArgumentException(
                    "Instrument with symbol '" + instrument.getSymbol() + "' already exists");
        }

        Instrument saved = instrumentRepository.save(instrument);
        log.info("Instrument created: id={}, symbol={}, exchange={}",
                saved.getInstrumentId(), saved.getSymbol(), saved.getExchange());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Instrument> getAllInstruments() {
        return instrumentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Instrument getInstrumentById(String instrumentId) {
        return instrumentRepository.findById(instrumentId)
                .orElseThrow(() -> new NoSuchElementException("Instrument not found: " + instrumentId));
    }
}
