# Setup log — what was installed, why, and what it changed

> **Living document.** Every install or system change gets a row here.
> Last updated: 2026-12-15 (Day 1)

## Installed

| # | What | Why | Effect on the Mac | Undo |
|---|---|---|---|---|
| 1 | **Command Line Tools** (Apple) | Compilers + git; Homebrew requires it | ~2 GB in `/Library/Developer/CommandLineTools` | `sudo rm -rf /Library/Developer/CommandLineTools` |
| 2 | **Homebrew** | Package manager that installs everything else | Lives in `/opt/homebrew`; added to PATH via `~/.zprofile` | Official uninstall script on brew.sh |
| 3 | **OpenJDK 21** (`openjdk@21`) | Java runtime + compiler for Spring Boot | `/opt/homebrew/opt/openjdk@21` | `brew uninstall openjdk@21` |
| 4 | **Maven** | Builds the project, downloads libraries | Also pulled in Homebrew's latest `openjdk` as its own dependency (unused by us) | `brew uninstall maven` |
| 5 | **Git** (Homebrew, 2.56.1) | Newer git than Apple's | Takes priority over Apple's git in PATH | `brew uninstall git` |
| 6 | **Docker Desktop** | Runs Kafka, Elasticsearch, PostgreSQL in containers | App in `/Applications`; Linux VM in the background while open; images under `~/Library/Containers/com.docker.docker` | Docker Desktop → Troubleshoot → Uninstall |
| 7 | **Ollama** | Free local LLM (Day 4) | Installed, **not running** (we skipped `brew services start`) → no RAM used | `brew uninstall ollama` |
| 8 | **IntelliJ IDEA** (optional) | Java IDE | ~3 GB in `/Applications` | Drag to Trash |

## Configuration changes

| Change | Why | Effect | Undo |
|---|---|---|---|
| Symlink `/Library/Java/JavaVirtualMachines/openjdk-21.jdk` | So macOS's `java` command and `java_home` find JDK 21 | `java -version` works system-wide | `sudo rm /Library/Java/JavaVirtualMachines/openjdk-21.jdk` |
| `JAVA_HOME` + `PATH` lines added to `~/.zshrc` | Make Java 21 the default for Terminal and Maven | Every new Terminal uses Java 21 | Delete those two lines from `~/.zshrc` |
| Docker Desktop memory set to 6 GB | Leave room for Java, Ollama, IDE on 16 GB | Docker can't use more than 6 GB | Docker Desktop → Settings → Resources |
| Rosetta disabled in Docker Desktop | Not needed: all images are ARM64-native | Install error gone; no Intel emulation | Re-tick in Settings → General |

## Project steps

| Step | Why | Effect |
|---|---|---|
| Created GitHub repo `incident-intelligence-system` | Version control, portfolio, CI/CD later | Public repo on GitHub |
| `git clone` into `~/projects/` | Local working copy | Folder `~/projects/incident-intelligence-system` |
| Generated Spring Boot 4.2.0 project (Spring Initializr) | Starting skeleton: web, kafka, validation, actuator | `pom.xml`, `mvnw`, `src/` added |
| `./mvnw package` | Prove the project builds | Downloads libraries into `~/.m2` (~hundreds of MB); JAR in `target/` |
| `docker compose up -d --wait` | Start Kafka + Kafka UI | Pulled 2 images (~1 GB); ~650 MB RAM while running; volume `kafka-data` |

## Running now / background

| Thing | Running? | Stop it with |
|---|---|---|
| Docker Desktop | When open | Quit the app |
| Kafka, Kafka UI | Yes (after `up`) | `docker compose stop` |
| Ollama | No | — |

## Disk used so far (approx.)

~8–10 GB total (Command Line Tools ~2 GB, Homebrew + Java + Maven ~1.5 GB, Docker Desktop + images ~3 GB, Maven libraries <1 GB, IntelliJ ~3 GB if installed).

## Code steps (Day 1)

| Step | Why | Effect |
|---|---|---|
| Replaced `application.properties` with `application.yml` | YAML is easier to read for nested config | Kafka address, topic names, actuator exposure in one file |
| Added `LogEvent`, `LogLevel`, `KafkaTopicsProperties`, `KafkaTopicConfig` | Log data model + topics declared in code | App startup creates `application-logs` and `application-logs-dlt` (3 partitions each) |
| Added producer config + `LogEventProducer` + `LogEventProducerTest` | Send `LogEvent` JSON to Kafka, keyed by service | `./mvnw test` runs a Mockito unit test (no Kafka needed) |
| Added `simulator/` package + `application-local.yml` + `LogGeneratorTest` | Publish realistic fake logs on demand | `POST /api/simulator/...` sends logs to `application-logs`; default profile is now `local` |
| Added consumer config, `LogEventConsumer`, `LogIngestionService`, `KafkaErrorHandlingConfig`, tests | Read logs back, validate, retry, DLT | Starting the app now consumes `application-logs` with group `incident-intel-processor`; `./mvnw test` = 8 tests, listeners off in tests |

## Code steps (Day 2)

| Step | Why | Effect |
|---|---|---|
| Branch `feature/day2-elasticsearch` | Keep Day 2 work separate until reviewed | — |
| Added Elasticsearch + Kibana to `docker-compose.yml` | Log search + dashboards | +~2.5 GB RAM while running; volume `es-data` |
| Added Spring Data Elasticsearch, `LogDocument`, `LogDocumentRepository`, `LogIndexer` | Store every consumed log in Elasticsearch | App startup creates index `application-logs`; each consumed log becomes one document |
| Added search API: `LogSearchService`, `LogSearchController`, `GlobalExceptionHandler`, `PageResponse` | Search logs + top recurring errors | `GET /api/logs`, `GET /api/logs/top-errors`; 13 tests |
| Built Kibana dashboard *Incident Intelligence – Logs* + exported to `kibana/incident-intelligence-logs.ndjson` | Visual view of errors | Data view `application-logs`; 5 charts: errors by service, errors over time, logs by level, top exceptions, recent errors |
