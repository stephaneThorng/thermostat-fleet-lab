# AGENTS.md

## What this repo is
Interview preparation lab: a "thermostat fleet" service in two bounded contexts, Installation (a technician
schedules, then completes, the fitting of a thermostat) and Fleet (control of the thermostats in service), linked by
the `InstallationCompleted` event. Inputs: REST API, RabbitMQ consumer, scheduled task. The brief is
`Projet lab Voltalis – consignes.md` (in French, left as is); the architecture and decisions are in `ARCHITECTURE.md`.

## Mandatory reading
A trivial change (text, comment, configuration value, a rename inside one file) needs only this file. Before
creating a building block or changing a behavior, read:
1. `docs/conventions/architecture.md`, `docs/conventions/consistency.md`, `docs/conventions/code-design.md`, the
   architecture below and `docs/GLOSSARY.md`.
2. `docs/conventions/languages/java.md`, and `docs/conventions/languages/java-examples.md` when writing a new building
   block.
3. `docs/conventions/testing.md` before writing a test; `docs/conventions/good-practices.md` before touching external
   input, identity, time, errors, logs or configuration; `docs/conventions/operations.md` before adding an outbound
   call, a cache, an in-memory store or a log; `docs/adr/` before a structural change.
4. `docs/DEVIATIONS.md` before imitating existing code: imitate the examples and the conventions, not a listed gap.

**The domain and the use cases are written by the user** (they must explain them in the interview): an agent does not
write code in `domain` or `application` unless explicitly asked. Configuration (Compose, Filebeat, HAProxy, Grafana…)
and adapters may be generated.

## Definition of done
- Every behavior change comes with its tests, written first (TEST-005).
- The diff contains only what the task requires (CONS-008). A gap you notice outside the task (rule identifier,
  file) is reported in your final answer, not fixed: the user decides whether to fix it or list it in
  `docs/DEVIATIONS.md`.
- The full build command below is green (TEST-007); a change visible from outside was exercised for real (TEST-009).

## Stack
- Java 25 (records, sealed interfaces, pattern matching in `switch`, virtual threads enabled).
- Spring Boot 4.2 (modular starters: `spring-boot-starter-webmvc`, `-data-jpa`, `-flyway`, `-rabbitmq`,
  `-actuator`); versions managed by the Spring Boot BOM, no hard-coded version for what it manages.
- MariaDB 11.8, schema managed by Flyway (`src/main/resources/db/migration`), connections in READ COMMITTED.
- RabbitMQ 4, exchange `lab.events`, queues and DLQ declared by the application.
- Observability: native ECS JSON logs, Micrometer Tracing (Brave), Actuator + Prometheus.
- Tests: JUnit 5, ArchUnit, Testcontainers 2 (MariaDB, RabbitMQ), `@MockitoBean` (no more `@MockBean` in Boot 4).
- Tooling: Maven Wrapper, Spotless (palantir-java-format), JaCoCo, JSpecify.
- Spring Modulith 2.2: module verification and documentation only; do **not** add `spring-modulith-starter-core` or
  `spring-modulith-events-*`: the outbox is hand-written (ADR-0003).

## Commands
No CI: everything runs locally; `make` lists the same commands as shortcuts (`Makefile`). Docker must be running for
integration tests.
1. One test while iterating: `./mvnw test -Dtest=ArchitectureTest`
2. Format: `./mvnw spotless:apply` (the build fails on unformatted code)
3. Full build, to declare done: `./mvnw verify` (compilation, formatting, unit tests, ArchUnit, Testcontainers, JaCoCo
   report in `target/site/jacoco`)
4. Run the application locally, MariaDB and RabbitMQ in containers: `./mvnw spring-boot:test-run`
5. Run the whole lab (two instances behind HAProxy): `./mvnw package -DskipTests`, then
   `docker build -t lab:$(git rev-parse --short HEAD) .`, then
   `LAB_VERSION=$(git rev-parse --short HEAD) docker compose up -d --wait`. Every `docker compose` command needs
   `LAB_VERSION`. Ports: see the top of `compose.yaml`.

Passwords (database, RabbitMQ): `.env.example`, to copy to `.env` (never committed), read by `compose.yaml`.

## Architecture
Repository-specific architecture, imposed by the brief (ARCH-010): a modular monolith, one hexagon per bounded
context ([ADR-0001](docs/adr/0001-modular-monolith.md)). It is inspired by
`docs/conventions/architectures/hexagonal.md` but follows the brief's naming, not HEXA-004 / HEXA-005, and follows
`docs/conventions/architectures/ddd.md` (DOMN-001 to DOMN-005).
- `domain` (`model`, `event`, `port`): aggregates, value objects, events and outbound ports. Standard library only
  (ARCH-001). Aggregates are rich ([ADR-0002](docs/adr/0002-ddd-in-the-hexagon.md)): the root holds the rules
  (`complete()`, `cancel()`, and on the Fleet side the setpoint change), changes its state and **returns the event**
  it produces (DOMN-003); a violated rule throws a business exception from the context's `sealed` hierarchy
  (DOMN-004). Do not rewrite them as pure functions or typed results.
- `application`: one use case per class, named `<Action>UseCase`, without interface (`ScheduleInstallationUseCase`,
  `CompleteInstallationUseCase`…), with one public `@Transactional` method `handle(...)`; it orchestrates the
  aggregate and the ports and opens the transaction (ARCH-003). It decides nothing.
- `adapter/in` (`rest`, `messaging`, `scheduler`) calls the use cases; `adapter/out` (`persistence`, `outbox`,
  `gateway`) implements the domain ports and translates (JPA entities, DTOs): a domain object never leaves as is
  (ARCH-004). Errors of a context are translated to Problem Details by one `@RestControllerAdvice` in `adapter/in/rest`.
- **Everything is in English**: code, comments, URLs, logs, ADRs and documentation. Only the brief is in French;
  `docs/GLOSSARY.md` maps its terms to the names in the code.
- Dependencies: `adapter` → `application` → `domain`. `installation` and `fleet` never import each other; `shared`
  holds technical code only (outbox, inbox).
- Composition: Spring (component scan, constructors); `Clock` provided by `com.lab.ClockConfiguration`.

## Layout
`$M` = `src/main/java/com/lab`, `$T` = `src/test/java/com/lab`.
- `$M/installation`, `$M/fleet`: the two bounded contexts, same structure (see Architecture).
- `$M/shared/outbox`: `Outbox` (where contexts append their events, with the request's trace), `OutboxMessage`,
  `OutboxMessageRepository`, `OutboxRelay` and its scheduler, the `lab.events` exchange.
- `$M/shared/inbox`: `Inbox`, the messages each consumer already applied (idempotent consumers).
- `$T/architecture/ArchitectureTest.java`: the architecture rules.
- `$T/TestcontainersConfiguration.java`: MariaDB, RabbitMQ and the gateway simulator for integration tests and
  `spring-boot:test-run`.
- `$T/IntegrationTest.java`: the annotation of every integration test (one shared context, scheduled relay and status
  synchronization off).
- `src/main/resources/db/migration`: Flyway migrations (`V<n>__<description>.sql`).
- `Makefile`: shortcuts for the commands above (`make` lists them).
- `Dockerfile`, `compose.yaml`, `haproxy/haproxy.cfg`: the image and the lab's environment; `haproxy/console.html`: a page
  to call the API from a browser (http://localhost:8080/console), served by HAProxy, not by the application.
- `monitoring/`: Prometheus's scrape configuration, Grafana's provisioning (data source, dashboard, alerts), and
  `monitoring/elk`: Filebeat, the ILM policy, and the scripts and objects that prepare Elasticsearch and Kibana.
- `scripts/`: data for the operations exercises (`seed-installations.sql`: 2 million installations), and
  `scripts/load/traffic.js`: traffic for a given time through HAProxy (k6: `docker compose run --rm load`).
- `gateway-simulator/`: WireMock mappings of the simulated thermostat gateway, used by the tests and the Compose file.

## How the conventions are enforced here
| Rule | Mechanism |
|---|---|
| ARCH-001, ARCH-006, TEST-003, brief rules 1, 2, 3 and 5 | `ArchitectureTest` (ArchUnit), in `./mvnw verify` |
| Module boundaries ([ADR-0003](docs/adr/0003-spring-modulith-verification.md)) | `ModularityTest` (Spring Modulith `verify()`), in `./mvnw verify` |
| ARCH-003, brief rule 6 (transaction around the use case) | `ArchitectureTest.useCasesShouldOpenTheTransaction` |
| ARCH-011 (outbox in the business transaction) | `JpaEventOutboxTest` (refused outside a transaction) |
| OPER-004 (trace kept across the outbox) | `InstallationControllerTest` (request → outbox), `OutboxRelayTest` (outbox → message), `InstallationCompletedListenerTest` (message → logs) |
| PRAC-016 (idempotent consumer), dead letter queue | `InboxTest`, `InstallationCompletedListenerTest` |
| The `InstallationCompleted` contract between the two contexts | `InstallationToFleetTest` (end to end) |
| US5: one status synchronization per minute across instances (ShedLock) | `DeviceStatusSyncSchedulerTest` |
| OPER-001 on the gateway (timeouts, circuit breaker) | `HttpDeviceGatewayTest`, against the WireMock simulator |
| US6: the read model ends up the same whatever the order of the events | `JdbcDeviceSummaryRepositoryTest`, `DeviceSummaryListenerTest`, `CustomerDevicesViewTest` |
| Business metrics (events by type, refused commands, outbox backlog), counted from startup | `OutboxMetricsTest`, `DeviceControllerTest`, `DeviceErrorHandlerTest` |
| HTTP latency histogram, no id in a metric tag | `PrometheusEndpointTest` |
| JAVA-009 (no `now()` without `Clock`) | `ArchitectureTest.timeShouldComeFromAnInjectedClock` |
| JAVA-008 (constructor injection) | `ArchitectureTest.NO_CLASSES_SHOULD_USE_FIELD_INJECTION` |
| JAVA-010 | Spotless (`spotless:check` in `verify`) |
| JAVA-015, TEST-010 | JaCoCo (`target/site/jacoco`); no Sonar server |
| JAVA-001 | `@NullMarked` in every `package-info.java`; no nullness checker, checked in review |
| Everything else | Review |

## Recipes
**Add a use case**: first write the behavior test in the aggregate (`$T/<context>/domain/model`, without Spring or test
double), then the use case in `$M/<context>/application`, tested with hand-written fakes of the ports (TEST-001).
Examples: EX-01 to EX-04 in `java-examples.md`.

**Add a REST route**: controller and DTOs in `$M/<context>/adapter/in/rest`, errors as Problem Details (400 validation,
404 unknown, 409 business rule, 429 debounce), tested through a real HTTP call.

**Add a table**: a new migration `V<n>__<description>.sql`, never change an applied migration (ARCH-009); JPA entity
and adapter in `adapter/out/persistence`, tested against MariaDB (Testcontainers).

## Pitfalls
- `JAVA_HOME` must point to a JDK 25: with a JDK 21, Maven fails with `release version 25 not supported`.
- Spring Boot 4: `@MockBean` no longer exists (use `@MockitoBean`); Jackson 3 (`tools.jackson`); test starters are per
  module (`spring-boot-starter-webmvc-test`…).
- Testcontainers 2: renamed artifacts (`testcontainers-mariadb`, `org.testcontainers.mariadb.MariaDBContainer`).
- MariaDB 11.8 in REPEATABLE READ raises error 1020 on concurrent writes, untranslated by Spring (500): keep the
  connections in READ COMMITTED (`application.yaml`) so that `@Version` reports the conflict.
- JPA entities carry `@SuppressWarnings("NotNullFieldNotInitialized")`: under `@NullMarked`, IntelliJ flags the
  fields left empty by the JPA constructor, which Hibernate fills by reflection. Do not make them `@Nullable`.
- Integration tests use `@IntegrationTest`, not their own `@SpringBootTest`: another configuration starts another
  context with its own containers, and the scheduled relay would take outbox messages from under the tests.

## Conventions version
0.8.0
