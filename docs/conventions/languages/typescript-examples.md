# TypeScript examples

One small, complete example per building block of `architectures/hexagonal.md`, on a neutral domain (customers
placing orders), with the same numbers as the examples of the other languages. In a repository with another
architecture, keep what each example shows for its rules and put the code where the repository's architecture says
(ARCH-010). Imitate the structure, the names and the tests; replace the
domain. Where a library is unavoidable, the example is illustrated with Kysely (SQL), Fastify (HTTP), the AI SDK (LLM
tools) and zod (schemas): keep the shape, use the repository's own libraries. Imports are omitted. The snippets are
taken from code that passes `npm run check` (`examples/typescript` in the conventions source repository), where the
modules this file only names (`StockSnapshot`, `NewOrder`, the DTOs, every test) are written in full.

## EX-01 — Identifier value object
Rules: CONS-004, PRAC-015, TSCR-003.

```ts
export type OrderId = Brand<string, 'OrderId'>;

export function newOrderId(): OrderId {
  return crypto.randomUUID() as OrderId;
}

/** Parses input a boundary already trusts. @throws InvalidValueError when the value is not a UUID */
export function parseOrderId(raw: string): OrderId {
  const orderId = tryParseOrderId(raw);
  if (orderId === undefined) {
    throw new InvalidValueError(`not an order id: ${raw}`);
  }
  return orderId;
}

/** Parses untrusted input (model output, free text): an invalid value is an expected outcome, not an error. */
export function tryParseOrderId(raw: string): OrderId | undefined {
  return normalizedUuid(raw) as OrderId | undefined;
}
```

`Brand` is `T & { readonly [brand]: Name }` over a `declare const brand: unique symbol`. `normalizedUuid` lower-cases:
the database returns lower-case identifiers, and branded strings are compared with `===`.

## EX-02 — Use case interface with its command, query and results
Rules: HEXA-001, HEXA-004, HEXA-005, CONS-005, PRAC-012, PRAC-015, PRAC-016, TSCR-002, TSCR-004, TSCR-005.

```ts
export interface OrderUseCase {
  /** Idempotent per customer: replaying a command returns already_placed with the first order's id. */
  placeOrder(command: PlaceOrderCommand): Promise<PlaceOrderResult>;

  /** Finds an order only for the customer who placed it. */
  findOrder(query: OrderQuery): Promise<OrderSummary | undefined>;
}

export interface PlaceOrderCommand {
  readonly customerId: CustomerId;
  readonly idempotencyKey: IdempotencyKey;
  readonly lines: readonly OrderLine[];
}

export type PlaceOrderResult =
  | { readonly kind: 'placed'; readonly orderId: OrderId }
  | { readonly kind: 'already_placed'; readonly orderId: OrderId }
  | { readonly kind: 'rejected'; readonly reason: RejectionReason };

/** @throws InvalidValueError when there is no line, or two lines for one product */
export function placeOrderCommand(
  customerId: CustomerId,
  idempotencyKey: IdempotencyKey,
  lines: readonly OrderLine[],
): PlaceOrderCommand {
  if (lines.length === 0) {
    throw new InvalidValueError('an order needs at least one line');
  }
  if (new Set(lines.map((line) => line.productId)).size < lines.length) {
    throw new InvalidValueError('an order has one line per product');
  }
  return { customerId, idempotencyKey, lines: [...lines] };
}
```

## EX-03 — Domain policy: a pure rule with an injected clock
Rules: ARCH-001, ARCH-002, HEXA-004, PRAC-003, PRAC-011, PRAC-013, TSCR-005, TSCR-008.

```ts
/** The only source of time (PRAC-003). Carries the shop's time zone, which defines "today". */
export interface Clock {
  now(): Temporal.Instant;
  readonly timeZone: string;
}

export function today(clock: Clock): Temporal.PlainDate {
  return clock.now().toZonedDateTimeISO(clock.timeZone).toPlainDate();
}

const DELIVERY_DAYS = 2;

/** Decides whether an order can be placed. Pure: everything it needs comes in, today included (ARCH-002). */
export class OrderPolicy {
  readonly #clock: Clock;

  constructor(clock: Clock) {
    this.#clock = clock;
  }

  evaluate(lines: readonly OrderLine[], stock: StockSnapshot): OrderDecision {
    const orderDate = today(this.#clock);
    if (stock.isClosedOn(orderDate)) {
      return { kind: 'rejected', reason: 'shop_closed' };
    }
    const isFullyInStock = lines.every((line) => stock.hasAtLeast(line.productId, line.quantity));
    return isFullyInStock
      ? { kind: 'accepted', orderDate, deliveryDate: orderDate.add({ days: DELIVERY_DAYS }) }
      : { kind: 'rejected', reason: 'out_of_stock' };
  }
}
```

## EX-04 — Service: orchestrates ports inside a transaction, decides nothing
Rules: ARCH-002, ARCH-003, HEXA-004, PRAC-008, PRAC-016, TSCR-005, TSCR-007, TSCR-010.

```ts
/** Orchestrates the ports inside a transaction; the decision itself is the policy's. */
export class OrderService implements OrderUseCase {
  readonly #orders: OrderRepositoryPort;
  readonly #transactions: TransactionPort;
  readonly #policy: OrderPolicy;

  // constructor: the three dependencies, stored as they are

  placeOrder(command: PlaceOrderCommand): Promise<PlaceOrderResult> {
    return this.#transactions.inTransaction(async () => {
      // Lock first: two concurrent replays cannot both pass the idempotency check (PRAC-008).
      // The unique constraint (customer_id, idempotency_key) is the backstop.
      const stock = await this.#orders.lockStock(command.lines);
      const existing = await this.#orders.findByIdempotencyKey(command.customerId, command.idempotencyKey);
      return existing === undefined ? this.#place(command, stock) : { kind: 'already_placed', orderId: existing };
    });
  }

  // findOrder: returns this.#orders.find(query.customerId, query.orderId)

  async #place(command: PlaceOrderCommand, stock: StockSnapshot): Promise<PlaceOrderResult> {
    const decision = this.#policy.evaluate(command.lines, stock);
    switch (decision.kind) {
      case 'rejected':
        return { kind: 'rejected', reason: decision.reason };
      case 'accepted': {
        const order: NewOrder = {
          id: newOrderId(),
          customerId: command.customerId,
          idempotencyKey: command.idempotencyKey,
          lines: command.lines,
          orderDate: decision.orderDate,
          deliveryDate: decision.deliveryDate,
        };
        await this.#orders.insert(order);
        return { kind: 'placed', orderId: order.id };
      }
    }
  }
}
```

## EX-05 — Outbound port and its repository adapter (illustrated with Kysely)
Rules: HEXA-003, ARCH-003, HEXA-004, HEXA-005, PRAC-008, PRAC-014, PRAC-018, TSCR-008, TSCR-010.

There is no thread to hold the transaction: `AsyncLocalStorage` carries it along the asynchronous chain that awaits
it. The table types (`OrderTables`) are generated from the schema in a repository and written by hand here. The pool
returns a date column as text (`pg.TypeOverrides`), read with `Temporal.PlainDate.from`.

```ts
/** Order storage. Holds no business rule: decisions belong to OrderPolicy. */
export interface OrderRepositoryPort {
  findByIdempotencyKey(customerId: CustomerId, key: IdempotencyKey): Promise<OrderId | undefined>;
  /** Locks the stock of these products until the current transaction ends, then reads it with the closed days. */
  lockStock(lines: readonly OrderLine[]): Promise<StockSnapshot>;
  /** Stores the order and its lines, and takes their quantities out of the stock. */
  insert(order: NewOrder): Promise<void>;
  find(customerId: CustomerId, orderId: OrderId): Promise<OrderSummary | undefined>;
}

/** Repositories that ask executor() join the transaction opened here, on the asynchronous chain that awaits it. */
export class KyselyTransactionAdapter implements TransactionPort {
  readonly #database: OrderDatabase;
  readonly #current = new AsyncLocalStorage<Transaction<OrderTables>>();

  inTransaction<T>(work: () => Promise<T>): Promise<T> {
    return this.#database.transaction().execute((transaction) => this.#current.run(transaction, work));
  }

  executor(): Kysely<OrderTables> {
    return this.#current.getStore() ?? this.#database;
  }
}

/** Stores and loads; decides nothing. Queries run in the transaction of KyselyTransactionAdapter, if one is open. */
export class SqlOrderRepository implements OrderRepositoryPort {
  readonly #transactions: KyselyTransactionAdapter;

  async lockStock(lines: readonly OrderLine[]): Promise<StockSnapshot> {
    const database = this.#transactions.executor();
    const productIds = lines.map((line) => line.productId);
    const quantities = await database
      .selectFrom('stock')
      .select(['product_id', 'quantity'])
      .where('product_id', 'in', productIds)
      .orderBy('product_id') // every transaction locks in the same order: no deadlock
      .forUpdate()
      .execute();
    const closedDays = await database.selectFrom('closed_days').select('day').execute();
    return new StockSnapshot(
      new Map(quantities.map((row) => [productId(row.product_id), row.quantity])),
      closedDays.map((row) => Temporal.PlainDate.from(row.day)),
    );
  }

  // constructors, findByIdempotencyKey, insert and find: plain mapping, no decision
}
```

## EX-06 — Inbound HTTP adapter: DTOs, parsing at the boundary, one error mapping (illustrated with Fastify)
Rules: HEXA-002, ARCH-004, ARCH-008, HEXA-005, CONS-005, PRAC-004, PRAC-006, PRAC-015, TSCR-005, TSCR-006.

```ts
export class PlaceOrderController {
  readonly #orders: OrderUseCase;

  register(app: FastifyInstance): void {
    app.post('/api/v1/orders', (request, reply) => this.#placeOrder(request, reply));
  }

  async #placeOrder(request: FastifyRequest, reply: FastifyReply): Promise<FastifyReply> {
    const customerId = requireAuthenticatedCustomer(request); // set by the auth hook, never from the body
    const command = toPlaceOrderCommand(parseRequest(PlaceOrderRequest, request.body), customerId);
    const result = await this.#orders.placeOrder(command);
    switch (result.kind) {
      case 'placed':
        return reply.status(201).send(placeOrderResponse(result.orderId));
      case 'already_placed':
        return reply.status(200).send(placeOrderResponse(result.orderId));
      case 'rejected':
        return problem(reply, 422, result.reason, undefined);
    }
  }
}

/** Unknown fields are dropped: a forged customerId is never read. */
export const PlaceOrderRequest = z.object({
  idempotencyKey: z.string().min(1).max(64),
  lines: z.array(z.object({ productId: z.string().min(1), quantity: z.int().min(1) })).min(1),
});

/** The single error mapping of the HTTP boundary (CONS-005), in the Problem Details format (ARCH-008). */
export function registerHttpErrors(app: FastifyInstance): void {
  app.setErrorHandler((error: FastifyError, request, reply) => {
    if (error instanceof InvalidRequestError || error instanceof InvalidValueError) {
      return problem(reply, 400, 'invalid_request', error.message);
    }
    if (error instanceof UnauthorizedError) {
      return problem(reply, 401, 'unauthorized', undefined);
    }
    if (error.statusCode !== undefined && error.statusCode < 500) {
      return problem(reply, error.statusCode, 'invalid_request', error.message); // the framework's own: invalid JSON
    }
    request.log.error({ err: error }, 'request failed');
    return problem(reply, 500, 'internal_error', undefined);
  });
}
```

`parseRequest` runs the schema's `safeParse` and throws `InvalidRequestError` with `z.prettifyError`. The customer is
a request decorator (`declareAuthenticatedCustomer`, `setAuthenticatedCustomer`) filled by the authentication hook.

## EX-07 — Inbound LLM tool: identity bound by the server (illustrated with the AI SDK)
Rules: HEXA-002, ARCH-004, CONS-005, PRAC-006, PRAC-012, PRAC-015, LLMS-003, LLMS-004.

The customer is the tool's context: the server sets it for each call (`toolsContext`) from the authenticated caller,
so the model never supplies an identity. The SDK validates the model's input against `inputSchema` before calling
`execute`. Unexpected errors are mapped once for all tools, by `hideToolErrors` in the composition root (EX-08):
without it, the SDK sends the error's message to the model.

```ts
export function createOrderTools(orders: OrderUseCase) {
  return {
    getOrderStatus: tool({
      description: "Returns the status and delivery date of one of the current customer's orders.",
      inputSchema: z.object({ orderNumber: z.string().describe('Order number given by the customer') }),
      contextSchema: z.object({ customerId: z.string() }),
      execute: async ({ orderNumber }, { context }): Promise<OrderStatusPayload> => {
        const customerId = parseCustomerId(context.customerId);
        const orderId = tryParseOrderId(orderNumber);
        if (orderId === undefined) {
          return { outcome: 'invalid_order_number', orderNumber };
        }
        const order = await orders.findOrder({ customerId, orderId });
        return order === undefined ? { outcome: 'not_found', orderNumber } : foundPayload(order);
      },
    }),
  };
}

/** What the model reads: owned by the adapter, never a domain object. Each outcome is named (LLMS-004). */
export type OrderStatusPayload =
  | { readonly outcome: 'found'; readonly orderNumber: string; readonly status: string; readonly deliveryDate: string }
  | { readonly outcome: 'not_found'; readonly orderNumber: string }
  | { readonly outcome: 'invalid_order_number'; readonly orderNumber: string };
```

## EX-08 — Composition root
Rules: ARCH-005, CONS-005, CONS-006, TSCR-009, TSCR-010.

```ts
/** The only place that knows the concrete classes (ARCH-005). Configuration arrives already parsed (CONS-006). */
export class OrderModule {
  readonly #orders: OrderUseCase;
  readonly #logger: FastifyBaseLogger;

  constructor(database: OrderDatabase, shopClock: Clock, logger: FastifyBaseLogger) {
    const transactions = new KyselyTransactionAdapter(database);
    this.#orders = new OrderService(new SqlOrderRepository(transactions), transactions, new OrderPolicy(shopClock));
    this.#logger = logger;
  }

  /** @param authenticate verifies the caller and calls setAuthenticatedCustomer, or rejects the request */
  httpServer(authenticate: onRequestHookHandler) {
    const app = Fastify({ loggerInstance: this.#logger });
    declareAuthenticatedCustomer(app);
    app.addHook('onRequest', authenticate);
    registerHttpErrors(app);
    const endpoints = [new PlaceOrderController(this.#orders)];
    endpoints.forEach((endpoint) => {
      endpoint.register(app);
    });
    return app;
  }

  /** Passed to generateText with toolsContext set from the authenticated customer. */
  llmTools() {
    return hideToolErrors(createOrderTools(this.#orders), this.#logger);
  }
}

/** The single error mapping of the tool boundary (CONS-005): the model reads a neutral text, the log the cause. */
export function hideToolErrors<TOOLS extends ToolSet>(tools: TOOLS, logger: Pick<FastifyBaseLogger, 'error'>): TOOLS {
  const hidden = Object.entries(tools).map(([name, each]) => {
    const execute = each.execute;
    if (execute === undefined) {
      return [name, each];
    }
    const guarded: typeof execute = async (input, options) => {
      try {
        const output: unknown = await execute(input, options);
        return output;
      } catch (error) {
        logger.error({ err: error, tool: name }, 'tool failed');
        // The model reads the message only; the cause stays on the server side.
        throw new Error(`The tool ${name} failed. Tell the customer to try again later.`, { cause: error });
      }
    };
    return [name, { ...each, execute: guarded }];
  });
  return Object.fromEntries(hidden) as TOOLS;
}
```

## EX-09 — Tests: domain without mocks, service with a hand-written fake, adapters through their framework
Rules: TEST-001, TEST-002, TEST-004, TEST-005, TEST-006, TEST-008, PRAC-010.

The compiled example also holds the repository test against a real database, with the concurrency test (two
simultaneous replays through `Promise.all`: one `placed`, one `already_placed`), and the HTTP test through a real call
(`listen({ port: 0 })`, then `fetch`).

```ts
function setUp() {
  const orders = new InMemoryOrderRepository(new Map([[KEYBOARD, 5]]));
  const clock = fixedClock(Temporal.Instant.from('2026-03-02T10:00:00Z'), 'Europe/Paris');
  return { orders, service: new OrderService(orders, new DirectTransactions(), new OrderPolicy(clock)) };
}

  it('should return the same order when the command is replayed', async () => {
    const { orders, service } = setUp();

    const orderId = placedId(await service.placeOrder(command(ALICE, 'k-1', 1)));
    const replay = await service.placeOrder(command(ALICE, 'k-1', 1));

    expect(replay).toEqual({ kind: 'already_placed', orderId });
    expect(orders.count()).toBe(1);
  });

// Hand-written fakes are second implementations of the ports, in the test sources (PRAC-010).
/** Hand-written fake: runs the work directly, as a test with one caller needs no isolation. */
export class DirectTransactions implements TransactionPort {
  inTransaction<T>(work: () => Promise<T>): Promise<T> {
    return work();
  }
}

/** Calls the tool through the SDK, as the model would: the test sees the schema the model gets and what it reads. */
  async function getOrderStatus(customer: CustomerId, input: unknown) {
    const model = modelCalling('getOrderStatus', input);
    const result = await generateText({
      model,
      tools: createOrderTools(orders),
      toolsContext: { getOrderStatus: { customerId: customer } },
      prompt: 'Where is my order?',
      stopWhen: stepCountIs(1),
    });
    return { model, content: result.steps[0]?.content.find((part) => part.type === 'tool-result')?.output };
  }

  it('should answer invalid for an order number that is not an identifier', async () => {
    const { content } = await getOrderStatus(ALICE, { orderNumber: 'my last order' });

    expect(content).toEqual({ outcome: 'invalid_order_number', orderNumber: 'my last order' });
  });
```

`modelCalling` is a `MockLanguageModelV4` (from `ai/test`) that calls one tool, then answers: its
`doGenerateCalls[1].prompt` is what the model reads back, which is how the test of `hideToolErrors` proves the cause
never reaches the model.

## EX-10 — Architecture test (illustrated with dependency-cruiser)
Rules: ARCH-001, HEXA-002, HEXA-003, ARCH-006, HEXA-004, TEST-003, TSCR-015.

```ts
const rules: IForbiddenRuleType[] = [
  {
    name: 'ARCH-001 domain depends only on the language',
    from: { path: DOMAIN },
    to: { pathNot: DOMAIN },
  },
  {
    name: 'HEXA-002 inbound adapters only call use cases',
    from: { path: INBOUND },
    to: { path: [OUTBOUND, PORTS] },
  },
  // Also: application → domain only; outbound adapters never reach inbound adapters or use cases; adapters never
  // use services. A second test checks file names: -use-case.ts, -port.ts, -service.ts.
];

async function violations(): Promise<string[]> {
  const result: IReporterOutput = await cruise(['src'], {
    validate: true, // without it the rules are not applied, and the test passes whatever the code does
    ruleSet: { forbidden: rules.map((rule) => ({ ...rule, severity: 'error' })) },
    doNotFollow: { path: 'node_modules' },
    tsConfig: { fileName: 'tsconfig.json' },
  });
  if (typeof result.output === 'string') throw new Error('expected a cruise result, got a report');
  return result.output.summary.violations.map(
    (violation) => `${violation.rule.name}: ${violation.from} → ${violation.to}`,
  );
}
```

## EX-11 — Aggregate: a business method that returns its event or throws a closed refusal
Rules: DOMN-002, DOMN-003, DOMN-004, ARCH-002, TSCR-004, TSCR-009. Only with `architectures/ddd.md`.

```ts
/** Aggregate root: changes only through its business methods, each of which returns the event it produces. */
export class Order {
  readonly #id: OrderId;
  readonly #customerId: CustomerId;
  #status: OrderStatus;

  private constructor(id: OrderId, customerId: CustomerId, status: OrderStatus) {
    this.#id = id;
    this.#customerId = customerId;
    this.#status = status;
  }

  /** A new order, once OrderPolicy has accepted it. */
  static place(id: OrderId, customerId: CustomerId): Order {
    return new Order(id, customerId, 'placed');
  }

  /** Rebuilds a stored order without applying the creation rules again. */
  static restore(id: OrderId, customerId: CustomerId, status: OrderStatus): Order {
    return new Order(id, customerId, status);
  }

  /** Cancels a placed order. @throws OrderNotCancellable when the order is no longer placed */
  cancel(cancelledAt: Temporal.Instant): OrderCancelled {
    if (this.#status !== 'placed') {
      throw new OrderNotCancellable(this.#id, this.#status);
    }
    this.#status = 'cancelled';
    return { kind: 'order_cancelled', orderId: this.#id, customerId: this.#customerId, cancelledAt };
  }
```

```ts
export class OrderNotCancellable extends Error {
  override readonly name = 'OrderNotCancellable';
  readonly kind = 'not_cancellable';
  readonly orderId: OrderId;
  readonly status: OrderStatus;
```

```ts
/** Every business rule an order can refuse: one closed set, mapped exhaustively at each inbound boundary. */
export type OrderRuleViolation = OrderNotCancellable;
```

The test needs no double: the aggregate is plain code (TEST-001).

```ts
  it('should refuse to cancel an order that is no longer placed', () => {
    const order = Order.restore(ORDER_ID, ALICE, 'cancelled');

    expect(() => order.cancel(NOW)).toThrow(OrderNotCancellable);
    expect(order.status).toBe('cancelled');
  });
```
