# Hexagonal architecture

Optional: a repository follows this file when its `AGENTS.md` says so (ARCH-010). It fits an application with
several entry points (HTTP, messages, LLM tools, jobs) and business rules worth isolating from them, and a legacy
code base being moved piece by piece behind ports. A small service, a script or a CRUD over one table does not need
it. The core rules still apply; this file adds the layers, their dependencies and their names. `ddd.md` adds
aggregates, domain events and bounded contexts on top of it.

```
            inbound adapters                                   outbound adapters
   (HTTP controllers, message consumers,             (persistence, external APIs, LLM clients,
        LLM tools, scheduled jobs, CLI)                       clocks, queues, files)
                  │                                                   │
                  │ calls                                             │ implements
                  ▼                                                   ▼
        ┌───────────────────── application ──────────────────────────────┐
        │  use case interfaces (inbound ports)   outbound ports          │
        │  services implementing the use cases, orchestrating the ports  │
        │            ┌──────────────── domain ─────────────────┐         │
        │            │ entities, value objects, policies (rules) │         │
        │            └───────────────────────────────────────────┘         │
        └──────────────────────────────────────────────────────────────────┘
   composition root: instantiates every class and wires adapters to ports (the only place that knows them all)
```

In these terms: the business operation of ARCH-003 is a service opening the transaction through a transaction port;
the external formats of ARCH-004 are DTOs owned by the adapters; the dependency check of ARCH-006 is an architecture
test that enforces HEXA-001 to HEXA-004 with ARCH-001.

## Example layout

One feature (`order`) with the types of the examples files. Names are types; each file is named as the language
wants (`OrderPolicy.java`, `order-policy.ts`). The example projects hold one feature only, so they skip that level.

```
src/
├── order/                                   one feature, one hexagon (HEXA-001)
│   ├── domain/                              rules and values: no framework, no I/O (ARCH-001)
│   │   ├── OrderId                          identifier, parsed once (CONS-004)
│   │   ├── OrderLine
│   │   ├── StockSnapshot                    what the policy needs, loaded by a port
│   │   ├── OrderDecision                    accepted | rejected: the decision as a value (PRAC-013)
│   │   └── OrderPolicy                      the decision itself, pure, with an injected clock (ARCH-002)
│   ├── application/
│   │   ├── usecase/
│   │   │   └── OrderUseCase                 interface, with PlaceOrderCommand, OrderQuery, PlaceOrderResult
│   │   ├── port/outbound/
│   │   │   ├── OrderRepositoryPort
│   │   │   └── TransactionPort
│   │   ├── model/                           shared by the use case and the ports (HEXA-006)
│   │   │   ├── OrderSummary                 read view
│   │   │   └── NewOrder                     record to store
│   │   └── OrderService                     implements OrderUseCase: orchestrates, decides nothing
│   └── adapter/
│       ├── inbound/                         call OrderUseCase only (HEXA-002)
│       │   ├── web/
│       │   │   ├── PlaceOrderController
│       │   │   ├── HttpErrors               the single error mapping of HTTP (CONS-005)
│       │   │   └── dto/                     PlaceOrderRequest, PlaceOrderResponse, ProblemDetail
│       │   └── llm/
│       │       ├── OrderTools               the customer comes from the server, never from the model
│       │       └── OrderStatusPayload
│       └── outbound/                        implement a port, and nothing else (HEXA-003)
│           └── persistence/
│               ├── SqlOrderRepository       implements OrderRepositoryPort
│               └── SqlTransactionAdapter    implements TransactionPort
├── billing/                                 another feature, same shape
└── config/                                  composition root: the only code that knows every class (ARCH-005)
    └── OrderModule
```

Tests mirror this tree: `domain/` tests without doubles, `application/` tests with hand-written fakes of the ports,
adapter tests through their framework, and one architecture test for the whole tree (ARCH-006).

### HEXA-001 — Layers: domain, application, adapters, composition root; one hexagon per feature
**MUST.** Organize each feature into `domain`, `application` (use cases, outbound ports, the data they share in `model`,
services) and `adapter` (`inbound`, `outbound`), plus one composition root for the whole application. A feature is a
vertical slice (ordering, billing…), not a technical layer.
*Why:* a reader finds any piece of code from two questions: which feature, which role.
*Checked by:* review.

### HEXA-002 — Inbound adapters only call use case interfaces
**MUST.** A controller, consumer, LLM tool or job calls a use case interface. It never calls an outbound port, a
repository, another adapter, or a service class directly.
*Why:* every entry point goes through the same business path, with the same rules and transactions.
*Checked by:* architecture test.

```
OrderController → PlaceOrderUseCase        ✔
OrderController → OrderRepositoryPort      ✘  skips the business rules
OrderController → PlaceOrderService        ✘  couples the adapter to an implementation
```

### HEXA-003 — Outbound adapters implement a port; adapters never depend on each other, on services, or call use cases
**MUST.** An outbound adapter implements exactly the port it serves and nothing else. Inbound and outbound adapters
do not know each other, and adapters of different technologies do not know each other; classes inside one adapter
(an adapter and its client, its mapper) may. No adapter depends on a service class.
*Why:* an adapter can be replaced or faked without touching anything else.
*Checked by:* architecture test (inbound/outbound, services, use cases), review (between technologies).

```
SqlOrderRepository ⇢ OrderRepositoryPort           ✔  realizes the port it serves
SqlOrderRepository → PlaceOrderUseCase              ✘  an outbound adapter never drives the application
```

### HEXA-004 — Application naming: `XxxUseCase`, `XxxService`, `XxxPort`
**SHOULD.** Name application types by their role:

| Element | Name | Example |
|---|---|---|
| Use case interface (inbound port), one per capability (PRAC-014) | `<Capability>UseCase` | `OrderUseCase` |
| Its implementation | `<Capability>Service` | `OrderService` |
| Outbound port | `<Concept><Role>Port` | `OrderRepositoryPort`, `PaymentGatewayPort` |
| Pure business rule in the domain | `<Concept>Policy` | `DiscountPolicy` |

*Why:* the name alone says which layer a type belongs to and what it may depend on.
*Checked by:* architecture test (where the repository has naming rules), review.

### HEXA-005 — Adapter naming `<Tech><Concept><Role>`; `XxxCommand`, `XxxQuery`, `XxxResult`
**SHOULD.** Name adapters after their technology, concept and role, and use case inputs and outputs after their intent:

| Element | Name | Example |
|---|---|---|
| Outbound adapter | `<Tech><Concept><Role>` | `SqlOrderRepository`, `StripePaymentGateway` |
| Inbound adapter | `<Action>Controller`, `<Concept>Tools`, `<Event>Consumer` | `PlaceOrderController` |
| Write input | `<Action>Command` | `PlaceOrderCommand` |
| Read input | `<Concept>Query` | `OrderQuery`, `OrderHistoryQuery` |
| Write output | `<Action>Result` | `PlaceOrderResult` |
| Read output | `<Concept>Summary` or `<Concept>View` | `OrderSummary` |
| Adapter data contract | `<Concept>Request`, `<Concept>Response`, `<Concept>Payload` | `PlaceOrderRequest` |

*Why:* consistent names make search and imitation reliable, for people and for tools.
*Checked by:* review.

### HEXA-006 — Each data type lives where its purpose says: rule, contract or format
**SHOULD.** Before creating a type, ask what it is for:

| The data… | Lives in | Example |
|---|---|---|
| carries a rule or an invariant, or is used to decide | `domain` | `OrderId`, `OrderLine`, `StockSnapshot`, `OrderDecision` |
| is the input or the outcome of one use case | `application/usecase`, with its interface | `PlaceOrderCommand`, `PlaceOrderResult` |
| is shared by a use case and a port: a read view, a record to store | `application/model` | `OrderSummary`, `NewOrder` |
| is a format of the outside world | the adapter that speaks it | `PlaceOrderRequest`, a table row, `OrderStatusPayload` |

A use case contract is made of domain values that are already valid (`CustomerId`, never a raw string): the adapter
parses (PRAC-015). A domain type is never created only to mirror a table: data that is only read is a view in
`application/model`, returned by the port as is. Each move between columns is one mapping, in one place.
*Why:* without the question, the same order exists three times, or the domain fills with types that decide nothing.
*Checked by:* review.
