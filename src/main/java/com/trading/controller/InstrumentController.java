package com.trading.controller;

import com.trading.model.Instrument;
import com.trading.service.InstrumentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for instrument reference data management.
 *
 * Endpoints:
 *  POST /api/instruments        → register new instrument
 *  GET  /api/instruments        → list all instruments
 *  GET  /api/instruments/{id}   → get instrument by ID
 */
@Slf4j
@RestController
@RequestMapping("/api/instruments")
@RequiredArgsConstructor
public class InstrumentController {

    private final InstrumentService instrumentService;

    @PostMapping
    public ResponseEntity<Instrument> createInstrument(@Valid @RequestBody Instrument instrument) {
        log.info("POST /api/instruments: id={}, symbol={}", instrument.getInstrumentId(), instrument.getSymbol());
        Instrument saved = instrumentService.createInstrument(instrument);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping
    public ResponseEntity<List<Instrument>> getAllInstruments() {
        return ResponseEntity.ok(instrumentService.getAllInstruments());
    }

    @GetMapping("/{instrumentId}")
    public ResponseEntity<Instrument> getInstrumentById(@PathVariable String instrumentId) {
        return ResponseEntity.ok(instrumentService.getInstrumentById(instrumentId));
    }
}
