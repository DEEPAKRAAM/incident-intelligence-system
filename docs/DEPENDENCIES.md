# Dependencies — what and why

> **Living document.** Every dependency we add gets a row here with the reason.
> Status: ✅ Added (in `pom.xml` / compose) · 📝 Planned (added on that day; version verified then)
> Last updated: 2026-12-15 (Day 1)

## Platform versions

| Item | Version | Why this version | Status |
|---|---|---|---|
| Java | 21 (LTS) | Long-term support, records, virtual threads, pattern matching | ✅ |
| Spring Boot | 4.2.0 | Current release; Spring Initializr no longer offers 3.x; Spring AI 2.1.0 is built against 4.2.0 | ✅ |
| Spring AI | 2.1.0 (BOM) | Current release, compatible with Boot 4.0–4.2, has Ollama + tool calling | 📝 Day 4 |
| Maven | 3.10.3 (+ Maven Wrapper `mvnw`) | Wrapper pins the Maven version so CI and EC2 builds match the laptop | ✅ |

## Backend (`pom.xml`)

| Dependency | Why we need it | Day | Status |
|---|---|---|---|
| `spring-boot-starter-parent` | Manages compatible versions of all Spring libraries | 1 | ✅ |
| `spring-boot-starter-webmvc` | REST controllers, embedded Tomcat, JSON | 1 | ✅ |
| `spring-boot-starter-kafka` | `KafkaTemplate` (producer), `@KafkaListener` (consumer), error handlers, DLT. Brings spring-kafka 4.2.0 + kafka-clients 4.4.0 | 1 | ✅ |
| `spring-boot-starter-validation` | `@Valid`, `@NotBlank` etc. on requests and log events | 1 | ✅ |
| `spring-boot-starter-actuator` | `/actuator/health` for EC2 checks and the CI/CD health check | 1 | ✅ |
| `spring-boot-starter-*-test` (webmvc, kafka, validation, actuator) | JUnit 5, Mockito, AssertJ, Spring test slices | 1 | ✅ |
| `spring-boot-starter-data-elasticsearch` | Index and search logs, aggregations. Brings the Elasticsearch Java client 9.5.6 | 2 | ✅ |
| `spring-boot-starter-data-elasticsearch-test` | Test support for Elasticsearch | 2 | ✅ |
| `spring-boot-starter-data-jpa` | Entities and repositories for PostgreSQL | 3 | 📝 |
| `postgresql` (JDBC driver) | Connect to PostgreSQL | 3 | 📝 |
| `flyway-core` + `flyway-database-postgresql` | Versioned SQL migrations (same schema locally and on EC2) | 3 | 📝 |
| `spring-ai-starter-model-ollama` | Spring AI `ChatClient` + Ollama, structured output, `@Tool` calling | 4 | 📝 |
| `springdoc-openapi-starter-webmvc-ui` | Swagger UI / OpenAPI spec (version compatible with Boot 4 verified on Day 6) | 6 | 📝 |
| `spring-boot-starter-security` | API-key filter for admin and Lambda endpoints | 6 | 📝 |
| Testcontainers (Kafka, PostgreSQL) | Integration tests against real containers | 9 | 📝 |

## Digest Lambda (`digest-lambda/pom.xml`)

| Dependency | Why | Day | Status |
|---|---|---|---|
| `aws-lambda-java-core` | `RequestHandler` interface and `Context` (logger, remaining time) | 8 | 📝 |
| `aws-lambda-java-events` | `ScheduledEvent` type for EventBridge input | 8 | 📝 |
| `jackson-databind` | JSON parsing/building | 8 | 📝 |
| JDK `java.net.http.HttpClient` | HTTP calls with timeouts, no extra library | 8 | built-in |

## Infrastructure (Docker images, all ARM64)

| Image | Why | Day | Status |
|---|---|---|---|
| `apache/kafka:4.3.2` (KRaft) | Official Kafka image, no ZooKeeper needed | 1 | ✅ |
| `kafbat/kafka-ui:v1.5.1` | See topics, messages, consumer lag in a browser (maintained fork of provectus Kafka UI) | 1 | ✅ |
| `elasticsearch:9.5.7` | Log storage and search. Same 9.5.x line as the Java client Boot 4.2 manages (`elasticsearch-client.version` 9.5.6) | 2 | ✅ |
| `kibana:9.5.7` (same version as ES) | Dashboards | 2 | ✅ |
| `postgres` | Relational data | 3 | 📝 |

Exact image tags are pinned in `docker-compose.yml` when each is added (no `latest`).

## Native tools

| Tool | Why | Status |
|---|---|---|
| Ollama + a ~3B model with tool-calling support (e.g. `qwen2.5:3b`, verified on Day 4) | Free local LLM inference using the Mac GPU | 📝 Day 4 |
| Docker Desktop | Runs local infrastructure | ✅ |
| IntelliJ IDEA | IDE (optional) | — |

## Notes

- **Jackson 3** (`tools.jackson`, 3.1.x) is the JSON library in Spring Boot 4. So we use Spring Kafka's `JacksonJsonSerializer` / `JacksonJsonDeserializer` (the older `JsonSerializer` targets Jackson 2).
- Mockito prints a "self-attaching agent" warning on Java 21 during tests. It's harmless today; we'll configure it properly on the CI/CD day.
