# AI-Powered Incident Intelligence System

Java 21 · Spring Boot 4.2 · Kafka · Elasticsearch · PostgreSQL · Spring AI + Ollama · AWS EC2 / Lambda / EventBridge / CloudWatch · GitHub Actions

Event-driven backend that ingests application logs, detects recurring failures, opens incidents, and uses a local LLM and a tool-calling AI agent to suggest (never execute) troubleshooting steps.

> 🚧 Work in progress. Features are marked ✅ only once implemented and tested.

## Design docs (kept up to date)

| Doc | What's inside |
|---|---|
| [Workflow](docs/WORKFLOW.md) | How the system works, in simple words |
| [HLD](docs/HLD.md) | Architecture, components, key decisions |
| [LLD](docs/LLD.md) | Packages, data model, Kafka, detection, AI agent internals |
| [API](docs/API.md) | REST endpoints, payloads, error format |
| [Infrastructure](docs/INFRASTRUCTURE.md) | Local setup, AWS plan, costs, resource inventory, cleanup |
| [Dependencies](docs/DEPENDENCIES.md) | Every dependency and why it's here |
| [Setup log](docs/SETUP.md) | What was installed, why, its effect, and how to undo it |
| [Interview prep](docs/INTERVIEW_PREP.md) | Questions, my first answers, and strong SDE2 answers |
| [Docker](docs/DOCKER.md) | What Docker does, our containers, every command we use |
