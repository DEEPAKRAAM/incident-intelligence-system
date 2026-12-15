# High-Level Design (HLD)

> **Living document.** Updated as each day's work lands.
> Status legend: ✅ Implemented & tested · 🚧 In progress · 📝 Planned
> Last updated: 2026-12-15 (Day 1, before coding)

## 1. Problem

Engineers lose hours searching logs, spotting repeated errors, guessing root causes and writing incident reports.
This system automates the boring part: it **ingests logs, detects recurring failures, opens incidents, and uses a local LLM + an AI agent to suggest (never execute) troubleshooting steps.**

Backend engineering is the core. AI is an add-on capability that must never break the core.

## 2. Goals and non-goals

| Goals | Non-goals |
|---|---|
| Event-driven log ingestion (Kafka) | Training or fine-tuning models |
| Searchable logs (Elasticsearch) | A chatbot UI |
| Threshold-based incident detection (PostgreSQL) | AI that changes systems (it only advises) |
| LLM analysis + tool-calling agent (Spring AI + Ollama) | Paid managed services (MSK, OpenSearch, RDS, Bedrock) |
| Real EC2 + Lambda + EventBridge + CloudWatch deployment | Multi-region / HA production setup |
| CI/CD with GitHub Actions | |

## 3. Architecture — local (full feature set)

```mermaid
flowchart TD
    GEN[Log Generator<br/>simulated services] -->|JSON, key = serviceName| K[(Kafka<br/>application-logs)]
    K --> C[Spring Boot Kafka Consumer]
    C -->|after retries fail| DLT[(Kafka<br/>application-logs-dlt)]
    C --> IDX[Log Indexer]
    C --> DET[Incident Detector]
    IDX --> ES[(Elasticsearch)]
    ES --> KB[Kibana dashboards]
    DET --> PG[(PostgreSQL)]
    DET -->|new / materially changed incident| AN[LLM Analysis Service]
    AN --> OL[Ollama LLM]
    AG[Investigation Agent] -->|tool calls| T[Read-only tools<br/>searchLogs · getIncidentDetails<br/>getRecentErrors · getServiceHealth]
    T --> ES
    T --> PG
    AG --> OL
    AN --> PG
    AG --> PG
    API[REST API + Dashboard] --> PG
    API --> ES
```

## 4. Architecture — AWS (deployment profile `ec2`)

```mermaid
flowchart LR
    EB[EventBridge Scheduler<br/>low-frequency schedule] --> L[Lambda: Java 21<br/>digest-lambda]
    L -->|GET /api/incidents/digest<br/>X-API-Key| EC2
    L -->|POST /api/digests<br/>idempotency key| EC2
    L --> CW[CloudWatch Logs]
    subgraph EC2[EC2 instance - ARM64]
      APP[Spring Boot app<br/>systemd service]
      PGE[(PostgreSQL<br/>Docker container)]
      APP --> PGE
    end
    GHA[GitHub Actions] -->|SSH deploy + health check| EC2
```

**Key decision:** Kafka, Elasticsearch, Kibana and Ollama are **too heavy for a small instance** and cost credits.
On EC2 they are **switched off by feature flags**. The app still works (incidents, digests, REST APIs) using PostgreSQL.
Logs reach the EC2 app through a protected HTTP ingest endpoint that uses **the same processing code** as the Kafka consumer.
Details and trade-offs: [INFRASTRUCTURE.md](INFRASTRUCTURE.md).

## 5. Components and responsibilities

| Component | Responsibility | Status |
|---|---|---|
| Log Generator | Simulates 4 services and 6 failure scenarios, reproducible by seed; triggered via `/api/simulator/**` (local profile only) | ✅ |
| Kafka | Durable buffer between producers and consumers, enables replay | ✅ |
| Kafka Consumer | Reads logs, retries, sends poison messages to DLT | ✅ |
| Log Ingestion Service | One entry point for processing a log (used by Kafka **and** HTTP ingest) | 🚧 validation + metrics done |
| Elasticsearch | Stores and searches raw logs, aggregations | ✅ indexing + search + top-errors |
| Kibana | Dashboards over Elasticsearch (5 charts, exported to `kibana/`) | ✅ |
| Incident Detector | Counts errors per fingerprint in time buckets, opens/updates incidents | 📝 |
| PostgreSQL | Source of truth for incidents, AI results, audit, digests | 📝 |
| LLM Analysis Service | Masks data, prompts Ollama, validates JSON, persists result | 📝 |
| Investigation Agent | Model-driven tool calling over 4 read-only tools, audited | 📝 |
| REST API | Query/manage incidents, trigger analysis/investigation, digests | 📝 |
| Dashboard | Minimal HTML page over the REST API | 📝 |
| EC2 | Hosts the Spring Boot app + PostgreSQL | 📝 |
| Lambda + EventBridge | Scheduled incident digest | 📝 |
| CloudWatch | Lambda logs and basic monitoring | 📝 |
| GitHub Actions | CI (build + test) and CD (deploy to EC2 + rollback) | 📝 |

## 6. Key design decisions

| # | Decision | Why |
|---|---|---|
| D1 | **One Spring Boot app** (modular packages), not microservices | 7–10 day scope; simpler deploy. Package boundaries keep it splittable later. |
| D2 | Kafka message key = `serviceName` | Per-service ordering; spreads load across partitions. |
| D3 | Every log has an `eventId` (UUID) | Makes duplicate processing detectable (at-least-once delivery). |
| D4 | Elasticsearch doc id = `eventId` | Re-indexing the same event overwrites, never duplicates. |
| D5 | Detection state lives in **PostgreSQL**, not in memory | Survives restarts, safe with multiple consumer instances. |
| D6 | Incident dedupe via **DB unique index** on fingerprint for active incidents | The database, not Java locks, enforces "one open incident per error type". |
| D7 | AI is **asynchronous and optional** | Ollama being down must never lose events or block ingestion. |
| D8 | Agent tools are **read-only, validated, limited, audited** | Safety: the model can only call what we expose. |
| D9 | Feature flags per integration (`app.kafka.enabled`, `app.elasticsearch.enabled`, `app.ai.enabled`) | Same JAR runs locally (all on) and on EC2 (light). |
| D10 | Spring Boot **4.2.0**, Spring AI **2.1.0**, Java 21 | Current, verified compatible; 3.x is no longer offered on Initializr. |
| D11 | Lambda runs **outside a VPC**, calls EC2 public endpoint with an API key | Avoids NAT Gateway cost. |
| D12 | Digest idempotency key = schedule window (e.g. `2026-12-15T06`) with unique constraint | Lambda retries can't create duplicate digests. |

## 7. Failure handling (summary)

| Failure | Behaviour |
|---|---|
| Bad/unparseable log message | Retried, then sent to `application-logs-dlt`; consumer keeps going |
| Elasticsearch down | Indexing retried; detection still runs (PostgreSQL) |
| Ollama down / slow | Incident saved; analysis marked `FAILED`/`PENDING`; can reanalyze later |
| Agent loops or misbehaves | Max tool calls, per-tool timeout, total timeout, then `FAILED` |
| EC2 down during Lambda run | Lambda times out cleanly, logs error to CloudWatch, EventBridge retry policy applies |
| Deploy fails health check | CI/CD rolls back to the previous JAR |

## 8. Related docs

[LLD](LLD.md) · [API](API.md) · [Infrastructure](INFRASTRUCTURE.md) · [Workflow](WORKFLOW.md) · [Dependencies](DEPENDENCIES.md)
