# Docker — what it does and every command we use

> **Living document.** New commands are added as we use them.
> Last updated: 2026-12-15 (Day 1)

## What is Docker? (simple words)

Docker runs software in **containers**: small, isolated boxes that already hold everything a program needs.
Instead of installing Kafka, Elasticsearch and PostgreSQL on your Mac, we **run them in containers**: start in seconds, delete cleanly, same setup on every machine.

| Word | Meaning |
|---|---|
| **Image** | The recipe / packaged software (e.g. `apache/kafka:4.3.2`). Downloaded once. |
| **Container** | A running copy of an image. |
| **Volume** | Storage that survives container restarts (e.g. `kafka-data` keeps Kafka's messages). |
| **Port mapping** | `9092:9092` = "Mac port 9092 → container port 9092", so apps on the Mac can reach it. |
| **Docker Compose** | Starts several containers together from one file: `docker-compose.yml`. |
| **Docker Desktop** | The Mac app that runs Docker (inside a small Linux VM). |

## Our `docker-compose.yml`

| Service | Image | Mac port | Why |
|---|---|---|---|
| `kafka` | `apache/kafka:4.3.2` | 9092 | Message queue for logs (KRaft mode, no ZooKeeper) |
| `kafka-ui` | `kafbat/kafka-ui:v1.5.1` | 8085 → http://localhost:8085 | See topics and messages in a browser |
| `elasticsearch` | `elasticsearch:9.5.7` | 9200 | Stores and searches logs. Security **off** (local only), heap 1 GB |
| `kibana` | `kibana:9.5.7` | 5601 → http://localhost:5601 | Dashboards over Elasticsearch |
| PostgreSQL | — | — | Added on Day 3 |

Things to notice in the file:
- `environment:` passes settings to the program inside the container.
- `healthcheck:` lets Docker know when Kafka is actually ready, not just started.
- `depends_on: condition: service_healthy` makes Kafka UI wait for a healthy Kafka.
- `KAFKA_HEAP_OPTS: -Xmx512m` caps memory to protect your 16 GB Mac.

## Commands we've run

Run them from the project folder (where `docker-compose.yml` is).

| Command | What it does |
|---|---|
| `docker run --rm hello-world` | Test that Docker works: runs a tiny container that prints a message; `--rm` deletes it afterwards |
| `docker compose up -d --wait` | Start all services in the background (`-d`) and wait until they're **healthy** (`--wait`) |
| `docker compose ps` | List this project's containers with status and ports |

## Everyday commands (you'll use these soon)

| Command | What it does |
|---|---|
| `docker compose logs -f kafka` | Follow Kafka's logs live (Ctrl+C to stop following) |
| `docker compose stop` | Stop containers, keep them and their data (fast restart later) |
| `docker compose start` | Start stopped containers again |
| `docker compose down` | Stop **and remove** containers and the network. **Data in volumes is kept** |
| `docker compose down -v` | ⚠️ Also deletes volumes = **all data is lost** (fresh start) |
| `docker compose restart kafka` | Restart one service |
| `docker stats --no-stream` | One-time snapshot of CPU/memory per container |
| `docker exec -it kafka bash` | Open a shell **inside** the Kafka container |
| `docker system df` | How much disk Docker uses |
| `docker system prune` | Remove stopped containers and unused images/networks to free disk |

## Kafka commands (run inside the container)

| Command | What it does |
|---|---|
| `docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list` | List topics |
| `docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic application-logs` | Show partitions of a topic |
| `docker exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic application-logs --from-beginning` | Print messages from a topic (Ctrl+C to stop) |
| `docker exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group incident-intel-processor` | See offsets and **consumer lag** |

| `echo 'payment-service\|this is not json' \| docker exec -i kafka /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server localhost:9092 --topic application-logs --reader-property parse.key=true --reader-property key.separator='\|'` | Send a raw (bad) message with a key, to test the DLT |
| `docker exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic application-logs-dlt --from-beginning --formatter-property print.headers=true` | Read the DLT **with headers** (shows why each record failed) |

## Kibana dashboard (saved in the repo)

| Command | What it does |
|---|---|
| `curl -s -X POST "localhost:5601/api/saved_objects/_import?overwrite=true" -H "kbn-xsrf: true" --form file=@kibana/incident-intelligence-logs.ndjson` | Re-creates the data view, 5 charts and dashboard (e.g. after `docker compose down -v`) |

## Measured memory

| Container | Memory |
|---|---|
| kafka | ~350 MB |
| kafka-ui | ~300 MB |
| elasticsearch (Day 2) | ~1.5 GB |
| kibana (Day 2) | ~1.0 GB |
| **Total, all 4** | **~3.4 GB** |

Tip: `docker compose stop kibana` frees ~1 GB when you're not using dashboards.

## Troubleshooting

| Problem | Fix |
|---|---|
| `port is already allocated` | Something else uses that port: `lsof -i :9092`, stop it, or change the Mac-side port |
| Container keeps restarting | `docker compose logs <service>` and read the last error |
| Docker commands hang | Make sure Docker Desktop is open and running |
