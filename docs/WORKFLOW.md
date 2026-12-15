# How the system works (in plain words)

> Living document. Updated as we build.
> Last updated: 2026-12-15 (Day 2)

## Words you'll see (simple meanings)

| Word | Simple meaning |
|---|---|
| **Log** | One line an app writes, e.g. *"Payment failed"* |
| **Kafka** | A **queue**: apps drop logs in, our app picks them up |
| **Topic** | A named queue inside Kafka (`application-logs`) |
| **Partition** | A **lane** inside a topic (we have 3 lanes) |
| **Producer / Consumer** | The one who **puts in** / the one who **takes out** |
| **Offset** | A **bookmark**: "I've read up to here" |
| **DLT** (Dead Letter Topic) | A **"problem pile"** for logs we couldn't handle |
| **Elasticsearch** | A **search engine** for our logs |
| **Index** | A **folder** in Elasticsearch where logs are kept |
| **Kibana** | A website that draws **charts** from Elasticsearch |
| **Incident** | A **ticket** opened when the same error keeps happening |
| **PostgreSQL** | A normal **database** (tables), our record book |
| **API / endpoint** | A **URL** you call to ask the app something |
| **AI agent** | An AI that can **use our tools** to investigate |
| **EC2** | A **computer rented** from AWS |
| **Lambda** | A **small function** AWS runs only when needed |
| **EventBridge** | An **alarm clock** in AWS that starts the Lambda |
| **CloudWatch** | Where AWS keeps the **logs** of the Lambda |

## The big story

**2 a.m. The payment service starts failing.** It keeps writing: *"Payment gateway timeout."*

1. **The logs join a queue (Kafka).** Nothing is lost, even if our app is busy.
2. **Our app reads every log.** If a log is broken, it goes to the **problem pile** (DLT) so it doesn't block the others.
3. **Every log is saved for searching (Elasticsearch).** Questions like *"payment errors in the last 10 minutes?"* get answered instantly. **Kibana** shows charts.
4. **The app spots a pattern.** One timeout is fine. **50 in 5 minutes is a problem**, so the app opens a **ticket** (incident). If a ticket is already open, it updates it instead of making a new one.
5. **The ticket is saved (PostgreSQL).**
6. **AI gives a first opinion (Ollama).** *"Likely cause? What should we check?"* If the AI is down, the ticket is still safe.
7. **An AI investigator digs deeper (agent).** It can only **look**, never change anything: search logs, read the ticket, list recent errors, check service health. It writes a report.
8. **The engineer wakes up to answers**, not 10,000 log lines, and marks the ticket **Resolved**.

**In the cloud (AWS):**

9. The app runs on a rented computer (**EC2**).
10. Every few hours an alarm clock (**EventBridge**) starts a small function (**Lambda**). It asks the app *"which tickets are still open?"*, writes a short **summary (digest)**, and saves it.
11. What Lambda did is written to **CloudWatch**.

**Shipping code (CI/CD):**

12. You push code to GitHub, and **GitHub Actions** builds and tests it. **Tests fail = nothing ships.**
13. Good code is copied to EC2 and restarted. If it's unhealthy, the **old version comes back** automatically.

## The code story: one log's journey through the files

> Every new file gets a line here: **what it does** and **why we need it**.

### Chapter 0: The app starts up

| File | What it does | Why we need it |
|---|---|---|
| `docker-compose.yml` | Starts Kafka, Kafka UI, Elasticsearch and Kibana | The app needs them running first |
| `pom.xml` | The list of libraries | Maven downloads exactly these |
| `IncidentIntelligenceApplication.java` | The `main()` method; the app starts here | Every Spring Boot app has one start point |
| `application.yml` | All settings (addresses, topic names, retries) | Change settings without changing code |
| `application-local.yml` | Laptop-only settings (simulator ON) | EC2 will use different settings |
| `KafkaTopicsProperties.java` | Reads topic settings into Java | App refuses to start if a setting is missing |
| `KafkaTopicConfig.java` | Creates the 2 Kafka topics if missing | Queues must exist before we use them |
| `LogDocument.java` + `LogDocumentRepository.java` | Create the Elasticsearch **folder** (index) | Logs need a place to be saved |

### Chapter 1: A log is created

*Example: "Payment gateway timeout after 3330 ms for order 42763"*

| File | What it does | Why we need it |
|---|---|---|
| `SimulatorController.java` | You call a URL, it creates fake logs | We have no real services |
| `FailureScenario.java` | The list of 7 fake failures | Same failures every time = easy testing |
| `LogGenerator.java` | Builds each log with random numbers | Makes logs look real |
| `LogEvent.java` + `LogLevel.java` | The **shape** of a log (id, time, service, level, message…) | Everyone uses the same format |
| `SimulatorConfig.java` + `SimulatorProperties.java` | Turn the simulator ON/OFF | Fake logs must never run on EC2 |

### Chapter 2: The log goes into the queue

| File | What it does | Why we need it |
|---|---|---|
| `LogEventProducer.java` | Sends the log to Kafka, labelled `payment-service` | Same label = same lane = stays in order |
| *Kafka* | Holds the log in `application-logs` | Nothing is lost if our app is busy |

### Chapter 3: The log is picked up and saved

| File | What it does | Why we need it |
|---|---|---|
| `LogEventConsumer.java` | Picks the log out of the queue | The app's **inbox** |
| `LogIngestionService.java` | The **manager**: check, save, count | Every log goes through one place |
| `LogIndexer.java` | Saves the log to Elasticsearch | Can be switched off on EC2 |
| `LogDocument.java` | Shape of the log inside Elasticsearch | Right shape = fast search |
| `LogDocumentRepository.java` | Talks to Elasticsearch | Spring writes this code for us |
| *Elasticsearch* | Keeps the log, using its `eventId` as the name | Same log twice = still one copy |
| *Kafka* | Moves the **bookmark** forward | After a restart, the app continues where it stopped |

### Chapter 4: Someone searches the logs

| File | What it does | Why we need it |
|---|---|---|
| `LogSearchController.java` | The URLs `GET /api/logs` and `/api/logs/top-errors` | The door for searching |
| `LogSearchCriteria.java` | Holds your filters (service, level, time…) | One tidy box instead of many loose values |
| `LogSearchService.java` | Asks Elasticsearch and checks limits | All search logic in one place |
| `PageResponse.java` | Returns results page by page | Every list looks the same |
| `RecurringError.java` | One "top error" row: service + error + count | Shows which errors repeat most |
| `GlobalExceptionHandler.java` | Turns mistakes into a clear error message | Same error format everywhere |

### Chapter 4b: Someone looks at charts

| File | What it does | Why we need it |
|---|---|---|
| `kibana/incident-intelligence-logs.ndjson` | Saved copy of the Kibana dashboard (5 charts + data view) | Re-create the dashboard with one command if Kibana is wiped |

### Chapter 5: When something goes wrong

| Problem | What happens | Files involved |
|---|---|---|
| **Broken log** (not JSON, missing service) | Goes straight to the **problem pile** (DLT), no retry | `InvalidLogEventException.java`, `KafkaErrorHandlingConfig.java` |
| **Short hiccup** (e.g. Elasticsearch restarting) | Tries **2 more times**, then the problem pile | `KafkaErrorHandlingConfig.java` |
| **Problem pile** (`application-logs-dlt`) | Keeps the log + a note saying why it failed | Can be checked or replayed later |

### Chapter 6: Tests (proving it works)

| Test | What it checks |
|---|---|
| `LogEventProducerTest.java` | Logs go to the right topic with the right label |
| `LogGeneratorTest.java` | Same seed = same messages; every log has a unique id |
| `LogIngestionServiceTest.java` | Good logs are saved; bad logs are rejected; works without Elasticsearch |
| `LogSearchServiceTest.java` | Filters build the right search; bad page sizes are rejected |
| `IncidentIntelligenceApplicationTests.java` | The whole app starts (without touching real data) |

## Common questions

**What is an incident?**
A ticket opened automatically when the **same error keeps happening** (e.g. 10+ payment timeouts in 5 minutes).

**What are "read-only tools"?**
Things the AI agent may use to **look**, never to change:

| Tool | What it looks at |
|---|---|
| `searchLogs` | Matching logs |
| `getIncidentDetails` | The ticket |
| `getRecentErrors` | Errors that repeat most |
| `getServiceHealth` | Is the service healthy? (fake data at first) |

The AI **picks** a tool; our Java code **runs** it. That's **AI tool calling**.

**What is EventBridge?**
An **alarm clock in AWS**. Set to "every 6 hours", it rings at 00:00, 06:00, 12:00 and 18:00, and each ring starts the Lambda once.

**Why do we need it?**
A Lambda can't start itself. Something has to wake it up.

**What does the Lambda do?**
1. Asks the app for **open tickets**.
2. Writes a short **summary** (digest).
3. Sends it back to be saved.
4. Writes "done" or "failed" to CloudWatch.

**What is a digest?**
A short list of open tickets at that moment:

> **Digest 06:00**: 2 open tickets
> - INC-1001 · payment-service · CRITICAL · gateway timeouts
> - INC-1004 · inventory-service · HIGH · database failures

It's a **regular snapshot**, so nothing open gets forgotten.

**Why Lambda and not a timer inside the app?**
- It runs for a few seconds, so there's no need for a server just for that.
- If the app is down, Lambda can still report *"app unreachable"*.
- **Honest answer:** a timer inside the app (`@Scheduled`) would also work. We chose Lambda to keep it separate and to learn serverless.

## In one breath

> Logs go into a **queue** (Kafka), get saved for **search** (Elasticsearch), repeated errors become **tickets** (PostgreSQL), **AI** explains them, the app runs on a **rented computer** (EC2), and a **small cloud function** (Lambda) sends a summary on a schedule.
