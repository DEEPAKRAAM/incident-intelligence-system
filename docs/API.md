# REST API

> **Living document.** Status legend: ✅ Implemented & tested · 🚧 In progress · 📝 Planned
> Last updated: 2026-12-15 (Day 1, before coding)
> Swagger UI (once added, Day 6): `http://localhost:8080/swagger-ui.html`

## Conventions

- Base path `/api`, JSON only, timestamps in ISO-8601 UTC.
- Pagination: `?page=0&size=20&sort=lastSeen,desc` (max `size` = 100). Response contains `content`, `page`, `size`, `totalElements`, `totalPages`.
- Auth header: `X-API-Key: <key>` where required (see the **Auth** column).
- Errors use RFC 9457 Problem Details (`application/problem+json`):

```json
{
  "type": "https://incidentintel/errors/validation",
  "title": "Validation failed",
  "status": 400,
  "detail": "size must be less than or equal to 100",
  "instance": "/api/incidents",
  "code": "VALIDATION_ERROR",
  "traceId": "a1b2c3d4",
  "fieldErrors": [{ "field": "size", "message": "must be less than or equal to 100" }]
}
```

## Endpoints

| Method | Path | Purpose | Auth | Success | Status |
|---|---|---|---|---|---|
| GET | `/api/incidents` | List incidents. Filters: `status`, `severity`, `serviceName`; paginated | read | 200 | 📝 |
| GET | `/api/incidents/{incidentId}` | Incident details (`INC-1001`) | read | 200 / 404 | 📝 |
| GET | `/api/incidents/summary` | Counts: total, open, by severity, by service | read | 200 | 📝 |
| GET | `/api/logs` | Search logs: `serviceName`, `logLevel`, `from`, `to` (ISO-8601), `correlationId`, `exceptionType`; `page` (≥0), `size` (1–100, default 20); newest first | read | 200 / 400 / 503 if ES off | ✅ |
| GET | `/api/logs/top-errors` | **Added:** top recurring ERRORs grouped by exceptionType + service. `serviceName` (optional), `minutes` 1–1440 (default 60), `limit` 1–50 (default 10) | read | 200 / 400 / 503 | ✅ |
| GET | `/api/incidents/{incidentId}/analysis` | Latest AI analysis | read | 200 / 404 | 📝 |
| PATCH | `/api/incidents/{incidentId}/status` | Change status. Body `{"status":"RESOLVED","note":"..."}` | admin | 200 / 409 invalid transition | 📝 |
| POST | `/api/incidents/{incidentId}/reanalyze` | Queue a new AI analysis | admin | 202 / 409 if one is running | 📝 |
| POST | `/api/incidents/{incidentId}/investigate` | Start an agent investigation (async) | admin | 202 + `investigationId` / 409 | 📝 |
| GET | `/api/incidents/{incidentId}/investigation` | Latest investigation (status, report, tools used) | read | 200 / 404 | 📝 |
| GET | `/api/incidents/digest` | Unresolved incidents in digest form (called by Lambda) | digest | 200 | 📝 |
| POST | `/api/digests` | **Added:** record a digest (called by Lambda). Idempotent on `digestKey` | digest | 201 / 409 duplicate | 📝 |
| GET | `/api/digests` | **Added:** digest history (dashboard) | read | 200 | 📝 |
| POST | `/api/logs/ingest` | **Added:** HTTP ingest for the EC2 profile (no Kafka there) | admin | 202 | 📝 |
| POST | `/api/simulator/scenarios/{scenario}?count=15` | **Dev only (local profile):** publish `count` ERROR logs for a failure scenario. Scenarios: `PAYMENT_GATEWAY_TIMEOUT`, `DATABASE_CONNECTION_FAILURE`, `NULL_POINTER`, `EXTERNAL_API_UNAVAILABLE`, `KAFKA_CONSUMER_FAILURE`, `INVENTORY_TIMEOUT`, `CACHE_CONNECTION_FAILURE`. `count` 1–1000 | none (local only) | 202 / 400 | ✅ |
| POST | `/api/simulator/traffic?count=50` | **Dev only:** publish normal INFO/WARN logs across all 4 services | none (local only) | 202 / 400 | ✅ |
| GET | `/actuator/health` | Liveness/readiness (CI/CD health check) | none | 200 | ✅ |

**Auth levels:** `none` · `read` (open locally, admin key on EC2) · `admin` · `digest` (Lambda's own key).

**Status transitions:** `OPEN → INVESTIGATING → RESOLVED`, `OPEN → RESOLVED`. `RESOLVED` is final (a new occurrence opens a new incident).

## Sample payloads

### GET /api/incidents/digest

```json
{
  "generatedAt": "2026-12-15T06:00:01Z",
  "unresolvedCount": 2,
  "bySeverity": { "CRITICAL": 1, "HIGH": 1 },
  "incidents": [
    {
      "incidentId": "INC-1001",
      "serviceName": "payment-service",
      "title": "Recurring SocketTimeoutException in payment-service",
      "severity": "CRITICAL",
      "status": "OPEN",
      "errorCount": 57,
      "lastSeen": "2026-12-15T05:58:40Z",
      "aiSummary": "Payment gateway calls timing out repeatedly."
    }
  ]
}
```

### POST /api/digests

```json
{
  "digestKey": "2026-12-15T06",
  "incidentCount": 2,
  "summary": { "...": "built by Lambda" },
  "source": "lambda"
}
```

### POST /api/incidents/{incidentId}/investigate → 202

```json
{ "investigationId": 42, "status": "PENDING", "statusUrl": "/api/incidents/INC-1001/investigation" }
```

## curl examples (filled in as each endpoint is implemented)

```bash
# health
curl -s localhost:8080/actuator/health

# 15 payment timeouts -> Kafka
curl -s -X POST "localhost:8080/api/simulator/scenarios/PAYMENT_GATEWAY_TIMEOUT?count=15"
# {"scenario":"PAYMENT_GATEWAY_TIMEOUT","published":15,"exampleService":"payment-service"}

# 50 normal logs
curl -s -X POST "localhost:8080/api/simulator/traffic?count=50"

# search: payment errors, 20 per page
curl -s "localhost:8080/api/logs?serviceName=payment-service&logLevel=ERROR"
# {"content":[...],"page":0,"size":20,"totalElements":15,"totalPages":1}

# search by time range
curl -s "localhost:8080/api/logs?from=2026-12-15T00:00:00Z&to=2026-12-15T23:59:59Z&size=5"

# top recurring errors in the last 24 h
curl -s "localhost:8080/api/logs/top-errors?minutes=1440"
# [{"serviceName":"payment-service","exceptionType":"java.net.SocketTimeoutException","count":15}]

# validation error -> 400 problem+json
curl -s -X POST "localhost:8080/api/simulator/traffic?count=5000"
# {"detail":"Validation failure","status":400,"title":"Bad Request"}
```
