# Interview prep

> Short answers to practise out loud. One section per day.
> Last updated: 2026-12-15 (Day 2)

## Day 1: Kafka

### 1. Why an `eventId` if Kafka already has offsets?

- Kafka can deliver the **same event twice**.
- A re-sent event gets a **new offset**, so offsets can't spot duplicates.
- `eventId` is fixed at the source, so we can **detect and skip** repeats (idempotency).

💡 **Remember:** offset = *position*. eventId = *identity*.
📝 My answer: 🟡 Right idea, but I said it stops re-sending. It doesn't; it **detects** repeats.

---

### 2. 3 partitions, 5 consumers in one group?

- One partition goes to **at most one consumer** in a group.
- So **3 work, 2 sit idle**.
- Idle ones take over if an active one dies (**rebalance**).
- To scale further, **add partitions** (you can't remove them later).

💡 **Remember:** max useful consumers = number of partitions.
📝 My answer: ✅ Correct.

---

### 3. Why does bad JSON skip retries?

- Retries only help **temporary** problems (network blip, service restarting).
- Bad data fails **the same way every time**.
- While retrying, every message **behind it in that partition is stuck**.
- So it goes **straight to the DLT** and the consumer moves on.

💡 **Remember:** retry temporary errors, never bad data.
📝 My answer: 🟡 I said *what* the code does, not *why*.

---

### 4. We commit the offset after processing. What can go wrong?

**Commit** = the consumer tells Kafka "done up to here", like a **bookmark**. After a restart it continues from the bookmark.

| Commit… | Crash in between → | Name |
|---|---|---|
| **After** processing (ours) | message processed **twice** | **At-least-once** |
| **Before** processing | message **lost** | **At-most-once** |

- We never lose messages but may get **duplicates**.
- `eventId` handles the duplicates (see Q1).

💡 **Remember:** at-least-once + idempotent processing = safe.
📝 My answer: ❌ I had it backwards (said it prevents re-reading) and called it "eventual consistency". Correct term: **at-least-once**.

## Day 2: Elasticsearch

### 1. `keyword` vs `text`?

- **keyword** = the **whole value, exactly** (`payment-service`). Good for filters, counting and sorting.
- **text** = **split into words** (`Payment` `gateway` `timeout`). Good for searching by a word.
- `serviceName` is matched exactly, so **keyword**. `message` is searched by words, so **text**.

💡 **Remember:** keyword = exact. text = words.
📝 My answer: 🟡 Mixed up. Both can be searched; the difference is *exact value* vs *split into words*.

---

### 2. Why is `eventId` the document id?

- Kafka can deliver the same log **twice**.
- Same id → Elasticsearch **overwrites** the same document instead of adding a copy.
- So search results never show duplicates (**idempotent** indexing).

💡 **Remember:** same id = same document = no duplicates.
📝 My answer: ❌ Said "to make the mapping right". It's about **duplicates**, not mapping.

---

### 3. Why 1 shard and 0 replicas? Production?

- **Shard** = a **piece** of the index (big data is split so many machines share the work).
- **Replica** = a **backup copy** of a shard, kept on **another** machine.
- We run **1 machine**, so a replica has nowhere to go. With 1 replica the index would stay **yellow**.
- **Production:** 3+ machines, **1+ replica** (survives a machine dying), shard count based on data size.

💡 **Remember:** shard = split for speed. replica = copy for safety.
📝 My answer: ❓ Didn't know.

---

### 4. Elasticsearch is down for 5 minutes. What happens?

- Each log fails, is **retried 2 times**, then goes to the **DLT** (problem pile). Nothing is lost.
- The logs also **stay in Kafka** (kept for 24 h here).
- ⚠️ Weakness: in 5 minutes, **many** logs land in the DLT and must be **replayed** later.
- **Better (production):** longer, growing waits between retries, or **pause** the consumer, so logs simply **wait in Kafka** until Elasticsearch is back.

💡 **Remember:** Kafka is the buffer, so wait instead of dumping to the DLT.
📝 My answer: 🟡 Right about retries and Kafka; missed that they end up in the **DLT**.

---

### 5. Why logs in Elasticsearch but incidents in PostgreSQL?

| | Elasticsearch | PostgreSQL |
|---|---|---|
| Best at | **Searching** huge amounts of text fast | **Correct, consistent** records |
| Data | Logs: written once, searched a lot | Incidents: **updated** often (count, status) |
| Guarantees | No transactions; new data visible after ~1 s | **Transactions** (all or nothing), **unique rules** (no duplicate incidents), **relations** (incident → analysis → report) |

💡 **Remember:** Elasticsearch = search. PostgreSQL = source of truth.
📝 My answer: 🟡 Right feeling ("dependable"); name the reasons: **transactions, unique rules, relations, updates**.
