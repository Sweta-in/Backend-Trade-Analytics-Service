-- ============================================================
-- Post-Trade Analytics & Reconciliation Platform
-- Database Schema - PostgreSQL
-- ============================================================

-- Drop tables if re-running (order matters due to FK)
DROP TABLE IF EXISTS reconciliation_results CASCADE;
DROP TABLE IF EXISTS trades CASCADE;
DROP TABLE IF EXISTS instruments CASCADE;

-- ============================================================
-- INSTRUMENTS TABLE
-- Stores reference data for financial instruments
-- ============================================================
CREATE TABLE IF NOT EXISTS instruments (
    instrument_id   VARCHAR(20)     PRIMARY KEY,
    symbol          VARCHAR(20)     NOT NULL UNIQUE,
    exchange        VARCHAR(50)     NOT NULL,
    sector          VARCHAR(50)     NOT NULL,
    currency        VARCHAR(10)     NOT NULL,
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Indexes for frequent lookups
CREATE INDEX IF NOT EXISTS idx_instruments_symbol   ON instruments(symbol);
CREATE INDEX IF NOT EXISTS idx_instruments_exchange ON instruments(exchange);
CREATE INDEX IF NOT EXISTS idx_instruments_sector   ON instruments(sector);

-- ============================================================
-- TRADES TABLE
-- Stores all ingested trade records
-- ============================================================
CREATE TABLE IF NOT EXISTS trades (
    trade_id        VARCHAR(36)         PRIMARY KEY,   -- UUID
    instrument_id   VARCHAR(20)         NOT NULL,
    price           NUMERIC(18, 6)      NOT NULL CHECK (price > 0),
    quantity        INTEGER             NOT NULL CHECK (quantity > 0),
    trade_type      VARCHAR(10)         NOT NULL CHECK (trade_type IN ('BUY', 'SELL')),
    timestamp       TIMESTAMP           NOT NULL,
    trader_id       VARCHAR(50)         NOT NULL,
    status          VARCHAR(20)         NOT NULL DEFAULT 'ACCEPTED',
    created_at      TIMESTAMP           NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_trades_instrument
        FOREIGN KEY (instrument_id)
        REFERENCES instruments(instrument_id)
        ON DELETE RESTRICT
);

-- Performance-critical indexes
-- Optimizes analytics queries by instrument and trader
CREATE INDEX IF NOT EXISTS idx_trades_instrument_id ON trades(instrument_id);
CREATE INDEX IF NOT EXISTS idx_trades_trader_id     ON trades(trader_id);
CREATE INDEX IF NOT EXISTS idx_trades_timestamp     ON trades(timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_trades_trade_type    ON trades(trade_type);
CREATE INDEX IF NOT EXISTS idx_trades_status        ON trades(status);

-- Composite index for P&L queries: instrument + type + timestamp
CREATE INDEX IF NOT EXISTS idx_trades_instrument_type_ts
    ON trades(instrument_id, trade_type, timestamp DESC);

-- ============================================================
-- RECONCILIATION_RESULTS TABLE
-- Stores results of the reconciliation engine
-- ============================================================
CREATE TABLE IF NOT EXISTS reconciliation_results (
    id              BIGSERIAL           PRIMARY KEY,
    trade_id        VARCHAR(36)         NOT NULL,
    status          VARCHAR(30)         NOT NULL CHECK (status IN ('MATCHED', 'MISMATCH', 'MISSING', 'ERROR')),
    message         TEXT,
    reconciled_at   TIMESTAMP           NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_recon_trade
        FOREIGN KEY (trade_id)
        REFERENCES trades(trade_id)
        ON DELETE CASCADE
);

-- Indexes for reconciliation report queries
CREATE INDEX IF NOT EXISTS idx_recon_trade_id     ON reconciliation_results(trade_id);
CREATE INDEX IF NOT EXISTS idx_recon_status       ON reconciliation_results(status);
CREATE INDEX IF NOT EXISTS idx_recon_reconciled_at ON reconciliation_results(reconciled_at DESC);

-- ============================================================
-- SEED DATA: Sample instruments (reference data)
-- ============================================================
INSERT INTO instruments (instrument_id, symbol, exchange, sector, currency) VALUES
    ('INS001', 'AAPL',  'NASDAQ', 'Technology',   'USD'),
    ('INS002', 'GOOGL', 'NASDAQ', 'Technology',   'USD'),
    ('INS003', 'MSFT',  'NASDAQ', 'Technology',   'USD'),
    ('INS004', 'JPM',   'NYSE',   'Financials',   'USD'),
    ('INS005', 'BAC',   'NYSE',   'Financials',   'USD'),
    ('INS006', 'GS',    'NYSE',   'Financials',   'USD'),
    ('INS007', 'XOM',   'NYSE',   'Energy',       'USD'),
    ('INS008', 'CVX',   'NYSE',   'Energy',       'USD'),
    ('INS009', 'JNJ',   'NYSE',   'Healthcare',   'USD'),
    ('INS010', 'PFE',   'NYSE',   'Healthcare',   'USD'),
    ('INS011', 'TSLA',  'NASDAQ', 'Automotive',   'USD'),
    ('INS012', 'AMZN',  'NASDAQ', 'ConsumerDisc', 'USD')
ON CONFLICT (instrument_id) DO NOTHING;
