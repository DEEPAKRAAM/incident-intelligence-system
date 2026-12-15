# Interview prep

> Short answers to practise out loud. One section per day.
> Last updated: 2026-12-15 (Day 1)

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
