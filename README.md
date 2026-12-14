# EVGrid — Electric Vehicle Charging Station Management Platform

Centralized EV charging network platform with station discovery (Open Charge Map + OpenStreetMap + Haversine radius search), concurrency-safe slot reservations, live charging telemetry over WebSocket STOMP & OCPP 2.0.1, idle-fee billing & sandbox payments, JWT role-based security, Transactional Outbox reliability, and operator analytics.

## Architecture

- **api-gateway (`8080` in Docker)**: Spring Cloud Gateway routing `/api/**`, `/ws/**`, and `/ocpp/**` to the 5 microservices.
- **station-service (`8081`)**: Station registration, ChargingPoint & Connector management, real-time availability caching (Redis), Open Charge Map v3 API sync, Haversine distance sorting/radius filtering.
- **booking-service (`8082`)**: Slot reservation & double-booking prevention combining Redis atomic TTL holds + PostgreSQL `SELECT ... FOR UPDATE` pessimistic locking + `@Version` optimistic locking + Flyway `btree_gist` exclusion constraint (`no_overlapping_active_bookings`), Resilience4j circuit breakers, expiry scheduler & cancellation.
- **session-service (`8083`)**: Charging session lifecycle (`INITIATED` → `CHARGING` → `PAUSED` → `COMPLETED`), simulated EV fast-charging taper telemetry, idle/overstay fee tracking, OCPP 2.0.1 WebSocket (`/ocpp/{chargePointCode}`) & REST simulator (`/api/ocpp/frame`), Resilience4j clients.
- **payment-service (`8084`)**: Automated invoice generation from session completion events via Transactional Outbox, itemized billing (energy + session fee + idle fee + 8% tax), sandbox payment gateway (capture, decline simulation, refund, idempotency keys).
- **notification-service (`8085`)**: Kafka event consumers & STOMP WebSocket relay (`/ws` → `/topic/stations`, `/topic/bookings`, `/topic/telemetry`, `/topic/payments`, `/topic/notifications`).
- **evgrid-common**: Shared domain events, HMAC-SHA256 JWT authentication & RBAC (`ROLE_DRIVER` / `ROLE_OPERATOR`), Transactional Outbox (`outbox_events` + relay scheduler + `/api/outbox`), Redis/in-memory hold & availability stores.
- **evgrid-local-suite (`8080`)**: Single-JAR local runner bundling all 5 services + React frontend static assets (`frontend/dist`) for instant zero-Docker startup.
- **frontend (`5173` dev / `3000` Docker / `8080` bundled)**: React + TypeScript + Vite + Leaflet (OpenStreetMap) + STOMP WebSocket dashboard.

## Running Locally (Single Executable JAR, No Docker Required)

1. **Build frontend + backend fat JAR and run tests**:
   ```powershell
   cd frontend; npm.cmd run build; cd ..
   Copy-Item -Recurse -Force frontend\dist\* evgrid-local-suite\src\main\resources\static\
   mvn package
   ```
2. **Start the full-stack platform (`http://localhost:8080`)**:
   ```powershell
   java -jar evgrid-local-suite\target\evgrid-local-suite-1.0.0.jar
   ```

## Running Full Distributed Stack (PostgreSQL + Redis + Kafka + API Gateway + 5 Microservices)

```bash
mvn clean package -DskipTests
docker compose up --build
```

Then open `http://localhost:3000`.
