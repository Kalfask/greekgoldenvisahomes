# 0002. RabbitMQ for async events, ShedLock for scheduled jobs

- Status: accepted
- Date: 2026-12-11

## Context
Some work must not run inside the HTTP request: evaluating a listing, notifying the agency, re-evaluating listings after a ruleset changes. It runs in the `worker` profile, a separate process from `api` (same jar, ADR-0001). Events must not be lost if a process or the broker is down, and they must be retried with a dead-letter path when they fail. Volume is small: tens to hundreds of events a day.

## Decision
- Spring Modulith writes every event to `event_publication` in the same transaction as the business change (outbox). After commit it is externalized with `@Externalized` to the topic exchange `agora.events` in RabbitMQ 4.
- Each consumer has its own quorum queue with a dead-letter exchange and DLQ. Retries use backoff before a message goes to the DLQ.
- Consumers are idempotent: they record the event id in `processed_event` in the same transaction as their work and skip ids they have already seen.
- Time-based jobs (activating rulesets whose `effectiveFrom` is today, cleanup) use Spring `@Scheduled` with ShedLock, so each job runs on one instance only.

## Alternatives considered
- **Postgres only** (worker polls `event_publication` with `SELECT … FOR UPDATE SKIP LOCKED`): works, but we would write retry with backoff, DLQ, routing and monitoring ourselves, which a broker already provides.
- **Kafka:** an event log built for replay and many independent readers. We need task queues where each message is one job done once. Heavier to run on one small server.
- **JobRunr for scheduled jobs:** another library and dashboard for a handful of nightly jobs that `@Scheduled` + ShedLock already cover.

## Consequences
+ No lost events: the database is the source of truth, the broker only transports. If RabbitMQ is down, events stay incomplete in `event_publication` and are sent again later.
+ Failures are visible and retryable: a failing message ends in a DLQ instead of disappearing.
+ A slow evaluation does not slow down the API.
− One more component to run, monitor and back up.
− Eventual consistency: after submit, the listing's eligibility result appears a moment later; the UI shows a pending state.
− Delivery is at least once, so every consumer must be idempotent; async tests need Testcontainers and waiting (Awaitility).
→ An integration test per consumer sends the same event twice and checks the effect happens once. A test stops RabbitMQ, commits a change, starts it again and checks the event arrives.

## Revisit if
We need to replay history or have many independent readers (analytics) → Kafka; the broker becomes operational weight with no benefit → Postgres only; we move to AWS stage 2 → Amazon MQ instead of the container.

## See also
- Architecture v2: pages 05 (flow), 06 (events & messaging), 11 (`event_publication`, `processed_event`, `shedlock` tables) in `docs/design/design.drawio`
- Developer Handbook §14
