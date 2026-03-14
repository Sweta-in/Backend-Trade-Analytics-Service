# Trade Analytics Platform

> **Post-Trade Analytics and Reconciliation Platform**  
> A production-quality backend simulating investment bank trade processing.

---

## System Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│              REST API Layer (HTTP/8080)                          │
│  TradeController │ InstrumentController │ AnalyticsController    │
│                  ReconciliationController                        │
└────────────────────────────┬────────────────────────────────────┘
                             │
┌────────────────────────────▼────────────────────────────────────┐
│                       Service Layer                              │
│  TradeService │ InstrumentService │ AnalyticsService             │
│               ReconciliationService                              │
└────────┬─────────────────────────────┬───────────────┬──────────┘
         │                             │               │
┌────────▼──────────┐  ┌──────────────▼─────┐  ┌──────▼──────────────────────────┐
│  Batch Processing │  │  Repository Layer   │  │  WebSocket Layer (STOMP/SockJS) │
│  TradeBatchProc.  │  │  TradeRepository    │  │  WebSocketConfig                │
│  ExecutorService  │  │  InstrumentRepo.    │  │  SimpMessagingTemplate          │
│  CountDownLatch   │  │  ReconcilRepo.      │  │  → /topic/trades                │
└───────────────────┘  └──────────┬──────────┘  └─────────────────────────────────┘
                                  │
                       ┌──────────▼─────────┐
                       │  PostgreSQL DB      │
                       │  trades             │
                       │  instruments        │
                       │  reconciliation_results │
                       └────────────────────┘
```

### Real-Time Flow

```
POST /api/trades
      │
      ▼
 TradeService.ingestTrade()
      │  saves to DB
      │  then...
      ▼
 SimpMessagingTemplate.convertAndSend("/topic/trades", TradeEvent)
      │
      ▼
 All WebSocket clients subscribed to /topic/trades receive JSON instantly
```

---

## Database Schema

```sql
instruments (instrument_id PK, symbol, exchange, sector, currency)
trades (trade_id PK, instrument_id FK, price, quantity, trade_type, timestamp, trader_id, status)
reconciliation_results (id PK, trade_id FK, status, message, reconciled_at)
```

All tables have compound indexes optimized for analytics query patterns.

---

## Folder Structure

```
trade-analytics-platform/
├── Dockerfile
├── docker-compose.yml
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/trading/
    │   │   ├── TradeAnalyticsPlatformApplication.java
    │   │   ├── batch/
    │   │   │   └── TradeBatchProcessor.java          ← ExecutorService multithreading
    │   │   ├── config/
    │   │   │   ├── AppConfig.java                    ← ObjectMapper, AsyncExecutor
    │   │   │   ├── DataInitializer.java              ← Seed data on startup
    │   │   │   └── WebSocketConfig.java              ← STOMP + SockJS broker config  🆕
    │   │   ├── controller/
    │   │   │   ├── TradeController.java
    │   │   │   ├── InstrumentController.java
    │   │   │   ├── AnalyticsController.java
    │   │   │   └── ReconciliationController.java
    │   │   ├── dto/
    │   │   │   ├── TradeRequest.java
    │   │   │   ├── TradeResponse.java
    │   │   │   ├── TradeEvent.java                   ← WebSocket broadcast payload   🆕
    │   │   │   ├── PnlResponse.java
    │   │   │   └── ReconciliationReport.java
    │   │   ├── exception/
    │   │   │   ├── TradeValidationException.java
    │   │   │   └── GlobalExceptionHandler.java
    │   │   ├── model/
    │   │   │   ├── Trade.java
    │   │   │   ├── Instrument.java
    │   │   │   └── ReconciliationResult.java
    │   │   ├── repository/
    │   │   │   ├── TradeRepository.java
    │   │   │   ├── InstrumentRepository.java
    │   │   │   └── ReconciliationResultRepository.java
    │   │   ├── service/
    │   │   │   ├── TradeService.java
    │   │   │   ├── InstrumentService.java
    │   │   │   ├── AnalyticsService.java
    │   │   │   └── ReconciliationService.java
    │   │   └── util/
    │   │       └── ValidationUtils.java
    │   └── resources/
    │       ├── application.properties
    │       └── db/
    │           └── schema.sql
    └── test/
        ├── java/com/trading/service/
        │   ├── TradeServiceTest.java                 ← 5 Mockito unit tests
        │   └── AnalyticsServiceTest.java             ← 5 Mockito unit tests
        └── resources/
            └── application-test.properties           ← H2 in-memory config
```

---

## Prerequisites

| Tool        | Version  |
|-------------|----------|
| Java        | 17+      |
| Maven       | 3.8+     |
| PostgreSQL  | 13+      |
| Docker      | 20+ (optional) |

---

## Running Locally (without Docker)

### 1. Start PostgreSQL

```bash
# Create database
psql -U postgres -c "CREATE DATABASE tradedb;"
```

### 2. Configure credentials

Edit `src/main/resources/application.properties`:
```properties
spring.datasource.username=your_user
spring.datasource.password=your_password
```

### 3. Build and run

```bash
cd trade-analytics-platform
mvn clean package -DskipTests
java -jar target/trade-analytics-platform-1.0.0.jar
```

The app will automatically initialize the schema and seed instruments.

---

## Running with Docker Compose

```bash
cd trade-analytics-platform
docker-compose up --build
```

This starts PostgreSQL and the application. Schema is auto-initialized.

---

## Sample API Requests

### 1. Ingest a Trade

```http
POST http://localhost:8080/api/trades
Content-Type: application/json

{
  "instrumentId": "INS001",
  "price": 175.50,
  "quantity": 200,
  "tradeType": "BUY",
  "timestamp": "2026-03-10T10:30:00",
  "traderId": "TRADER_ALPHA"
}
```

**Response (201 Created):**
```json
{
  "tradeId": "550e8400-e29b-41d4-a716-446655440000",
  "instrumentId": "INS001",
  "instrumentSymbol": "AAPL",
  "price": 175.50,
  "quantity": 200,
  "tradeType": "BUY",
  "traderId": "TRADER_ALPHA",
  "status": "ACCEPTED"
}
```

### 2. List Instruments

```http
GET http://localhost:8080/api/instruments
```

### 3. Add an Instrument

```http
POST http://localhost:8080/api/instruments
Content-Type: application/json

{
  "instrumentId": "INS013",
  "symbol": "NVDA",
  "exchange": "NASDAQ",
  "sector": "Technology",
  "currency": "USD"
}
```

### 4. Calculate P&L for a Trade

```http
GET http://localhost:8080/api/analytics/pnl/{tradeId}
```

**Response:**
```json
{
  "tradeId": "...",
  "instrumentId": "INS001",
  "symbol": "AAPL",
  "tradeType": "SELL",
  "realizedPnl": 5200.000000,
  "unrealizedPnl": 0,
  "message": "Realized P&L for SELL matched against BUY tradeId=... (FIFO). PnL = (175.50 - 149.50) x 200 = 5200.0000 USD"
}
```

### 5. Net P&L by Instrument

```http
GET http://localhost:8080/api/analytics/pnl/instrument/INS001
```

### 6. Run Reconciliation

```http
POST http://localhost:8080/api/reconciliation/run
```

**Response:**
```json
{
  "generatedAt": "2026-03-13T22:17:49",
  "totalReconciled": 1234,
  "matched": 1220,
  "mismatches": 8,
  "missing": 6,
  "errors": 0,
  "summary": { "MATCHED": 1220, "MISMATCH": 8, "MISSING": 6 }
}
```

### 7. View Reconciliation Report

```http
GET http://localhost:8080/api/reconciliation/report
```

### 8. Trigger High-Volume Batch Job

```http
POST http://localhost:8080/api/batch/run?count=5000
```

**Response:**
```json
{
  "status": "COMPLETE",
  "requested": 5000,
  "succeeded": 4982,
  "failed": 18,
  "chunksProcessed": 10,
  "elapsedMs": 3421,
  "throughputPerSecond": "1456.3"
}
```

### 9. Trade Statistics

```http
GET http://localhost:8080/api/trades/stats
```

### 10. Health Check

```http
GET http://localhost:8080/actuator/health
```

---

## WebSocket — Real-Time Trade Feed

When a trade is created via `POST /api/trades`, a `TradeEvent` is immediately broadcast to all connected WebSocket clients.

### Connection Details

| Property | Value |
|---|---|
| Handshake endpoint | `ws://localhost:8080/ws-trades` (SockJS) |
| Subscribe topic | `/topic/trades` |
| Protocol | STOMP over SockJS |

### JavaScript Client (Browser Console)

```javascript
// Load SockJS + STOMP from CDN
const s1 = document.createElement('script');
s1.src = 'https://cdn.jsdelivr.net/npm/sockjs-client@1/dist/sockjs.min.js';
document.head.appendChild(s1);

const s2 = document.createElement('script');
s2.src = 'https://cdn.jsdelivr.net/npm/@stomp/stompjs@7/bundles/stomp.umd.min.js';
document.head.appendChild(s2);

// After ~1 s for scripts to load
setTimeout(() => {
  const client = new StompJs.Client({
    webSocketFactory: () => new SockJS('http://localhost:8080/ws-trades'),
    onConnect: () => {
      console.log('✅ Connected');
      client.subscribe('/topic/trades', msg => {
        console.log('📨 Trade event:', JSON.parse(msg.body));
      });
    }
  });
  client.activate();
}, 1500);
```

### Example Message Received

```json
{
  "tradeId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "price": 185.50,
  "quantity": 100,
  "tradeType": "BUY",
  "instrumentId": "INS001",
  "instrumentSymbol": "AAPL",
  "traderId": "TRADER_ALPHA",
  "timestamp": "2026-03-14T11:00:00",
  "eventType": "TRADE_CREATED"
}
```

### Server Log (on broadcast)

```
[WS] Broadcasting TradeEvent to /topic/trades: tradeId=f47ac10b..., type=BUY, instrument=INS001, price=185.50
```

---

## Running Tests

```bash
mvn test
```

Tests use an H2 in-memory database. No PostgreSQL required for unit tests.

---

## Performance Optimizations

| Area                  | Optimization                                                |
|-----------------------|-------------------------------------------------------------|
| Connection Pool       | HikariCP with pool-size=20, pre-warmed minimum-idle=5       |
| Batch Inserts         | Hibernate batch_size=50, order_inserts=true                 |
| Read Queries          | `@Transactional(readOnly=true)` avoids write-lock overhead  |
| Index Coverage        | Composite indexes for P&L and reconciliation queries        |
| Concurrency           | ExecutorService fixed thread pool (10 workers)              |
| Bulk Status Update    | Single JPQL UPDATE instead of N individual saves            |
| FIFO P&L Matching     | ASC-ordered index scan, no full table scan needed           |

---

## Key Design Decisions

- **UUID for trade IDs** – globally unique, no coordination required for distributed insert
- **FIFO P&L matching** – industry standard FIFO method for realized P&L calculation  
- **BigDecimal throughout** – avoids floating-point rounding errors in financial calculations
- **Separate DTO / Entity layers** – prevents accidental field exposure and allows versioning
- **Structured logging** – every log entry includes trade/instrument ID for traceability
- **CountDownLatch** – safe thread coordination in batch processor without busy-wait
- **WebSocket in-process broker** – simple broker for single-node; swap to `enableStompBrokerRelay()` (RabbitMQ/ActiveMQ) for multi-node with zero changes to `TradeService`
- **TradeEvent as slim DTO** – only broadcast-relevant fields, decoupled from the REST `TradeResponse` for independent versioning

---

## Monitoring

| Endpoint                         | Description              |
|----------------------------------|--------------------------|
| `GET /actuator/health`           | Application health       |
| `GET /actuator/metrics`          | JVM and HTTP metrics     |
| `GET /actuator/info`             | App version info         |
