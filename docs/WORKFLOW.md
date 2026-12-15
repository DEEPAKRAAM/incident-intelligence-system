# How the system works — the short story

> **Living document.** Updated as features are built.
> Last updated: 2026-12-15 (Day 1, before coding)

## The story

**It's 2 a.m. and the payment service starts failing.**

Every few seconds it writes the same complaint into its log: *"Payment gateway timeout."*

**1. The logs get in line.**
Every log is placed on a conveyor belt called **Kafka**. Nothing gets lost, even if the next stage is busy or restarting.

**2. The system reads every log.**
Our Spring Boot app picks logs off the belt. If one log is broken and can't be read after a few tries, it goes to a separate pile (the **Dead Letter Topic**) so it doesn't block the others.

**3. Every log is filed for searching.**
Each log is stored in **Elasticsearch**, so any question like *"show payment errors from the last 10 minutes"* is answered instantly. **Kibana** turns this into charts.

**4. The system notices a pattern.**
One timeout is noise. **Fifty in five minutes is a problem.**
The app groups similar errors and counts them. When the count crosses the limit, it opens an **incident**, a ticket that says *"payment-service is having recurring timeouts."*
If the ticket is already open, it updates the same ticket instead of creating duplicates.

**5. The ticket is recorded.**
The incident, its history, and everything learned about it are saved in **PostgreSQL**, the system's record book.

**6. AI gives a first opinion.**
The app hides sensitive data, then asks a local AI model (**Ollama**):
*"Here's the incident and some sample logs. What's the likely cause, and what should we check?"*
The answer comes back as structured JSON and is saved with the ticket.
If the AI is down, the ticket is still safe and the analysis can be retried later.

**7. An AI investigator digs deeper.**
When asked, an **AI agent** investigates. It has four read-only tools: *search logs, read the incident, list recent errors, check service health.*
It decides which tool to use, looks at the result, uses another if needed, and then writes a report with evidence and recommendations.
It **only advises**. It can't change anything or close the ticket.

**8. The on-call engineer wakes up to answers, not a log flood.**
Using the **REST API** or dashboard, they see the incident, the AI's analysis and the investigation report, fix the issue, and mark the ticket **Resolved**.

## The cloud chapter (AWS)

**9.** The app runs on a server in the cloud (**AWS EC2**).

**10.** On a schedule, a timer (**EventBridge**) wakes up a small function (**AWS Lambda**).
Lambda asks the app for all unresolved incidents, writes a short **digest** and saves it back.
Each time slot has a unique key, so a retry never creates a duplicate.

**11.** Every Lambda run is logged in **CloudWatch**, so we can see whether it worked and why it failed.

## The delivery chapter (CI/CD)

**12.** A code push triggers **GitHub Actions**, which builds and tests the app. **If tests fail, nothing ships.**

**13.** Code on `main` is deployed to EC2 automatically. The app is restarted and health-checked, and it **rolls back** to the last working version if the check fails.

## Common questions (FAQ)

**What is an incident?**
A ticket the system opens automatically when the **same error keeps happening** (e.g. 10+ payment timeouts in 5 minutes), so the problem is tracked until someone resolves it.

**What are "read-only tools"?**
Java methods the AI agent is allowed to call that can only **look at** data and never change it.

| Tool | What it looks at |
|---|---|
| `searchLogs` | Finds matching logs in Elasticsearch (service, time, level, exception) |
| `getIncidentDetails` | Reads the incident ticket from PostgreSQL |
| `getRecentErrors` | Lists the most repeated recent errors for a service |
| `getServiceHealth` | Status, response time, error rate (simulated at first) |

The AI only **chooses** which tool to use and with what inputs. Our Java code validates the inputs, runs the tool, records the call and returns the result. The worst a mistake can do is read something.

**Is that "AI tool calling"?**
Yes. The model decides which tool to call; our code executes it and sends the result back to the model.

**What is EventBridge?**
AWS's scheduler, an **alarm clock in the cloud**. Set to "every 6 hours", it triggers at 00:00, 06:00, 12:00 and 18:00, and each trigger starts the Lambda once.

**Why do we need EventBridge?**
Lambda can't start itself; it only runs when something triggers it. EventBridge is that trigger, so the job runs automatically without a server running 24/7 just to watch the clock.

**What does the Lambda run?**
A small Java program, the digest job:
1. Calls the EC2 app (`GET /api/incidents/digest`) to fetch unresolved incidents.
2. Builds a digest: count, severity breakdown, incident IDs, services and summaries.
3. Sends it back (`POST /api/digests`); the app saves it in PostgreSQL.
4. Logs the outcome to CloudWatch ("success, 2 incidents" or "EC2 timed out").

**What is a digest?**
A short summary report of all **unresolved incidents** at that moment, for example:

> **Digest 2026-12-15 06:00**: 2 unresolved incidents
> - INC-1001 · payment-service · CRITICAL · gateway timeouts
> - INC-1004 · inventory-service · HIGH · DB connection failures

**So the digest is basically to keep track of unresolved incidents?**
Yes. It's a **regular snapshot** saved on a schedule. Over time the history shows whether things are getting better or worse, and that no open incident is forgotten.

**Why Lambda, and not just a scheduled job inside the app?**
- A job that runs for seconds every few hours doesn't need its own server. Lambda runs only when triggered, and you pay only for those seconds.
- The scheduler stays separate from the app: if the app is down, Lambda can still report "EC2 unreachable" in CloudWatch.
- **Honest interview answer:** a Spring `@Scheduled` method could do the same job. We chose Lambda to keep scheduling separate and to show serverless skills. Being able to explain this trade-off is what interviewers look for.

## In one breath

> Logs flow through **Kafka**, get searchable in **Elasticsearch**, repeated errors become **incidents** in **PostgreSQL**, **AI** explains them and an **agent** investigates them, the app runs on **EC2**, and **Lambda** sends a scheduled digest.
