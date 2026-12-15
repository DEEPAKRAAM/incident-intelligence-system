# Infrastructure

> **Living document.** Status legend: ✅ Implemented & tested · 🚧 In progress · 📝 Planned
> Last updated: 2026-12-15 (Day 1, before coding)
> ⚠️ Nothing in AWS has been created yet. Every AWS item below gets verified in the console **before** creation.

## 1. Local machine

| Item | Value |
|---|---|
| Mac | Apple M5, 16 GB RAM, ARM64 (aarch64), macOS 26.5 |
| Java | OpenJDK 21.0.13 (Homebrew) ✅ |
| Maven | 3.10.3 ✅ |
| Docker | 29.10.1, Rosetta disabled, all images ARM64-native ✅ |
| Git | 2.56.1 ✅ |
| Ollama | installed, not running until Day 4 ✅ |

### Local services (Docker Compose) and memory budget

| Service | Port | Memory (approx.) | Added on | Status |
|---|---|---|---|---|
| Kafka 4.3.2 (KRaft mode, no ZooKeeper) | 9092 | ~0.35 GB measured (heap capped 512 MB) | Day 1 | ✅ compose verified |
| Kafka UI v1.5.1 (kafbat) | 8085 | ~0.3 GB measured | Day 1 | ✅ compose verified |
| Elasticsearch 9.5.7 (single node, heap 1 GB, security off locally) | 9200 | ~1.5 GB | Day 2 | ✅ compose verified (green) |
| Kibana 9.5.7 | 5601 | ~0.8–1 GB | Day 2 | ✅ compose verified |
| PostgreSQL | 5432 | ~0.2 GB | Day 3 | 📝 |
| Ollama (native, **not** Docker — uses the Mac GPU) | 11434 | ~2.5–3.5 GB with a 3B model | Day 4 | 📝 |
| Spring Boot app (native JVM) | 8080 | ~0.5 GB | Day 1 | 📝 |

Total with everything running ≈ 7–8 GB → fits 16 GB alongside IntelliJ and a browser. Docker Desktop memory limit: 6 GB.
Tip: stop Kibana when not using it.

## 2. AWS plan

### Why not run everything on EC2?
Kafka + Elasticsearch + Kibana + Ollama need ~6–8 GB RAM. An instance that size burns credits fast, and a 3B LLM on a CPU-only instance is very slow.
**So the EC2 profile (`ec2`) runs only the Spring Boot app + PostgreSQL.** Kafka/ES/AI are switched off with feature flags; logs reach the app through a protected HTTP ingest endpoint that uses the same processing code. Incidents, digests and the Lambda integration genuinely work end to end.

### Planned AWS resources

| Resource | Planned config | Why needed | Cost notes (verify before creating) | Status |
|---|---|---|---|---|
| EC2 instance | ARM64 (Graviton), e.g. `t4g.small` (2 GB) — pick from the instance types the console marks **Free Plan eligible** | Hosts app + PostgreSQL | Running hours use credits. Stop when not demoing. | 📝 Day 7 |
| EBS root volume | gp3, smallest size that fits (≈ 20 GB) | OS, JAR, PostgreSQL data | Charged **even when the instance is stopped**. Delete on termination = ON. | 📝 Day 7 |
| Public IPv4 | Auto-assigned (no Elastic IP unless needed) | Lambda + GitHub Actions reach the app | AWS charges for public IPv4 addresses (uses credits). | 📝 Day 7 |
| Security group | 22 from **my IP only**; 8080 (or 443) open for Lambda, protected by API key | Network access control | No charge | 📝 Day 7 |
| Key pair | ED25519 | SSH login | No charge | 📝 Day 7 |
| Lambda function | Java 21, **arm64**, 512 MB, 30 s timeout, **not in a VPC** | Scheduled digest | Requests + GB-seconds use credits / free allowance | 📝 Day 8 |
| IAM execution role | Only `AWSLambdaBasicExecutionRole` (write own logs) | Least privilege | No charge | 📝 Day 8 |
| EventBridge Scheduler schedule | Low frequency (e.g. every 6 h while testing, then disable) | Triggers Lambda | Invocations may be charged | 📝 Day 8 |
| CloudWatch log group | `/aws/lambda/incident-digest`, **retention 7 days** | Logs + troubleshooting | Ingestion + storage charged | 📝 Day 8 |
| AWS Budget | Monthly budget with email alerts | Visibility | Alerts are **not** spending limits | 📝 Day 7 (first thing) |
| IAM user/role for GitHub Actions | Only if needed for security-group updates during deploy | CI/CD | No charge | 📝 CI/CD day |

**Avoided on purpose:** NAT Gateway, Load Balancer, MSK, OpenSearch, RDS, Bedrock, Elastic IP (unless required), S3 (unless required).

### Networking decisions
- Lambda **outside a VPC** → no NAT Gateway needed; it calls the EC2 public address.
- Lambda has no fixed IP, so the app port can't be IP-restricted. Mitigation: API key on every endpoint, only `/actuator/health` exposed, rate limiting, HTTPS where practical (decided on Day 7).
- SSH (22) restricted to my IP. GitHub Actions deploy: temporarily allow the runner's IP during the deploy, then revoke (decided on the CI/CD day).

## 3. AWS resource inventory (update the moment anything is created or deleted)

| Resource | ID / name | Region | Created | Deleted | Verified gone |
|---|---|---|---|---|---|
| — | — | — | — | — | — |

## 4. Cleanup checklist (Day 10)

- [ ] Disable then delete the EventBridge schedule
- [ ] Delete the Lambda function
- [ ] Delete the CloudWatch log group(s)
- [ ] Delete the Lambda IAM role (if not reused)
- [ ] Terminate the EC2 instance
- [ ] Confirm the EBS volume is gone (EC2 → Volumes)
- [ ] Delete leftover snapshots (EC2 → Snapshots)
- [ ] Release any Elastic IP (EC2 → Elastic IPs)
- [ ] Delete the custom security group and key pair
- [ ] Remove GitHub Actions deploy secrets
- [ ] Check Billing → Bills / Cost Explorer for anything still running
- [ ] Check **every region** you touched for orphaned resources

## 5. CI/CD (GitHub Actions) 📝

- **CI** on every push and pull request: checkout → Java 21 → Maven cache → `mvn verify` (compile + tests) → package JAR → report.
- **CD** on `main` only, after CI passes: copy JAR over SSH → `releases/<git-sha>.jar` → switch `current.jar` symlink → `systemctl restart` → poll `/actuator/health` → on failure, switch symlink back to the previous release and restart.
- Secrets (`EC2_HOST`, `EC2_USER`, `EC2_SSH_KEY`, …) stored in GitHub Actions Secrets, never in the repo.
- Cost: public-repo GitHub Actions minutes on standard runners are free (verify current limits on the CI/CD day).
