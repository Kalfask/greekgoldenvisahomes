# 0001. Modular monolith with Spring Modulith

- Status: accepted
- Date: 2026-12-11

## Context
One developer builds the platform as a side project, about 10 hours a week. The system has distinct parts: eligibility (the Golden Visa check and its rules), listings, moderation, leads, agencies, search, media and notifications. The eligibility rules follow Greek law and will change for reasons outside our control. A change in the law must not ripple into listings, moderation or leads.

## Decision
One deployable: a single Spring Boot jar that runs in two roles, profile `api` (HTTP) and profile `worker` (queues, scheduled jobs). Each module is a top-level package under `com.agora`. A module talks to another only through public classes in that module's root package or by listening to its events. It never imports another module's internal packages and never reads or writes another module's tables.

## Alternatives considered
- **Microservices:** too much operational work for one developer (pipelines, deploys, monitoring per service), and "listing + evaluation + event" would need a distributed transaction (saga) instead of one local transaction. Higher AWS cost.
- **Layered monolith (controller/service/repository):** fast to start, but nothing stops any service from using any repository. Dependencies grow in every direction, and a change in the rules can break unrelated features.

## Consequences
+ One build, one deploy, one local transaction, easy debugging.
+ Clear boundaries: the eligibility domain stays pure Java and is tested in isolation; a module could later be extracted into a service because its boundary already exists.
− Discipline: some extra code (public API, events) instead of direct calls.
− Everything scales together; one module cannot get more resources alone.
→ `ModularityTests` (Spring Modulith `ApplicationModules.verify()`) runs on every pull request and fails the build when a module uses another module's internals. ArchUnit keeps the eligibility domain free of Spring, JPA and the system clock.

## Revisit if
One part needs different scaling or deploy cadence than the rest, for example re-evaluating all listings after a law change slows down the API. First step then: run the `worker` profile on its own machine, same jar.

## See also
- Architecture v2: pages 02 (containers), 03 (modules), 13 (module internals) in `docs/design/design.drawio`
- Developer Handbook §1.8 (ADR template), §14 (profiles and messaging)
