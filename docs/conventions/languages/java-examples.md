# Java examples

One small, complete example per building block of `architectures/hexagonal.md`, on a neutral domain (customers
placing orders). In a repository with another architecture, keep what each example shows for its rules and put the
code where the repository's architecture says (ARCH-010).
Imitate the structure, the names and the tests; replace the domain. Where a library is unavoidable, the example is
illustrated with jOOQ (SQL), Javalin (HTTP) and LangChain4j (LLM tools): keep the shape, use the repository's own
libraries. Imports and `package` lines are omitted; every class is `@NullMarked` (JAVA-001). The snippets are taken
from code that compiles and passes its tests (`examples/java` in the conventions source repository), where the
classes this file only names (`StockSnapshot`, `NewOrder`, the DTOs, every test) are written in full.

## EX-01 — Identifier value object
Rules: CONS-004, PRAC-015, JAVA-003.

```java
@NullMarked
public record OrderId(UUID value) {

    public static OrderId newId() {
        return new OrderId(UUID.randomUUID());
    }

    /** Parses input a boundary already trusts. @throws IllegalArgumentException when the value is not a UUID */
    public static OrderId parse(String raw) {
        return new OrderId(UUID.fromString(raw.trim()));
    }

    /** Parses untrusted input (model output, free text): an invalid value is an expected outcome, not an error. */
    public static Optional<OrderId> tryParse(String raw) {
        try {
            return Optional.of(parse(raw));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
```

## EX-02 — Use case interface with its command, query and results
Rules: HEXA-001, HEXA-004, HEXA-005, CONS-005, PRAC-012, PRAC-015, PRAC-016, JAVA-002, JAVA-003, JAVA-004.

```java
@NullMarked
public interface OrderUseCase {

    /** Idempotent per customer: replaying a command returns AlreadyPlaced with the first order's id. */
    PlaceOrderResult placeOrder(PlaceOrderCommand command);

    /** Finds an order only for the customer who placed it. */
    Optional<OrderSummary> findOrder(OrderQuery query);

    record PlaceOrderCommand(CustomerId customerId, IdempotencyKey idempotencyKey, List<OrderLine> lines) {
        public PlaceOrderCommand {
            if (lines.isEmpty()) {
                throw new IllegalArgumentException("an order needs at least one line");
            }
            if (lines.stream().map(OrderLine::productId).distinct().count() < lines.size()) {
                throw new IllegalArgumentException("an order has one line per product");
            }
            lines = List.copyOf(lines);
        }
    }

    record OrderQuery(CustomerId customerId, OrderId orderId) {}

    sealed interface PlaceOrderResult {
        record Placed(OrderId orderId) implements PlaceOrderResult {}
        record AlreadyPlaced(OrderId orderId) implements PlaceOrderResult {}
        record Rejected(RejectionReason reason) implements PlaceOrderResult {}
    }
}
```

## EX-03 — Domain policy: a pure rule with an injected clock
Rules: ARCH-001, ARCH-002, HEXA-004, PRAC-003, PRAC-011, PRAC-013, JAVA-005, JAVA-009.

```java
@NullMarked
public final class OrderPolicy {

    private static final int DELIVERY_DAYS = 2;

    private final Clock clock;

    /** @param clock carries the shop's time zone, which defines "today" (PRAC-003) */
    public OrderPolicy(Clock clock) {
        this.clock = clock;
    }

    public OrderDecision evaluate(List<OrderLine> lines, StockSnapshot stock) {
        LocalDate today = LocalDate.now(clock);
        if (stock.isClosedOn(today)) {
            return new OrderDecision.Rejected(RejectionReason.SHOP_CLOSED);
        }
        boolean isFullyInStock = lines.stream().allMatch(line -> stock.hasAtLeast(line.productId(), line.quantity()));
        return isFullyInStock
                ? new OrderDecision.Accepted(today, today.plusDays(DELIVERY_DAYS))
                : new OrderDecision.Rejected(RejectionReason.OUT_OF_STOCK);
    }
}

@NullMarked
public sealed interface OrderDecision {
    record Accepted(LocalDate orderDate, LocalDate deliveryDate) implements OrderDecision {}
    record Rejected(RejectionReason reason) implements OrderDecision {}
}
```

## EX-04 — Service: orchestrates ports inside a transaction, decides nothing
Rules: ARCH-002, ARCH-003, HEXA-004, PRAC-008, PRAC-016, JAVA-004, JAVA-008.

```java
@NullMarked
public final class OrderService implements OrderUseCase {

    private final OrderRepositoryPort orders;
    private final TransactionPort transactions;
    private final OrderPolicy policy;

    // constructor: the three dependencies, stored as they are

    @Override
    public PlaceOrderResult placeOrder(PlaceOrderCommand command) {
        return transactions.inTransaction(() -> {
            // Lock first: two concurrent replays cannot both pass the idempotency check (PRAC-008).
            // The unique constraint (customer_id, idempotency_key) is the backstop.
            StockSnapshot stock = orders.lockStock(command.lines());
            return orders.findByIdempotencyKey(command.customerId(), command.idempotencyKey())
                    .<PlaceOrderResult>map(PlaceOrderResult.AlreadyPlaced::new)
                    .orElseGet(() -> place(command, stock));
        });
    }

    // findOrder: returns orders.find(query.customerId(), query.orderId())

    private PlaceOrderResult place(PlaceOrderCommand command, StockSnapshot stock) {
        return switch (policy.evaluate(command.lines(), stock)) {
            case OrderDecision.Rejected rejected -> new PlaceOrderResult.Rejected(rejected.reason());
            case OrderDecision.Accepted accepted -> {
                OrderId orderId = OrderId.newId();
                orders.insert(new NewOrder(orderId, command.customerId(), command.idempotencyKey(), command.lines(),
                        accepted.orderDate(), accepted.deliveryDate()));
                yield new PlaceOrderResult.Placed(orderId);
            }
        };
    }
}
```

## EX-05 — Outbound port and its repository adapter (illustrated with jOOQ)
Rules: HEXA-003, ARCH-002, HEXA-004, HEXA-005, CONS-004, PRAC-008, PRAC-014 (the port documents its contract).

`Orders` and `Stock` are the table classes. A repository generates them from its schema; the compiled example writes
them by hand, which is the only difference.

```java
/** Order storage. Holds no business rule: decisions belong to OrderPolicy. */
@NullMarked
public interface OrderRepositoryPort {

    Optional<OrderId> findByIdempotencyKey(CustomerId customerId, IdempotencyKey key);

    /** Locks the stock of these products until the current transaction ends, then reads it with the closed days. */
    StockSnapshot lockStock(List<OrderLine> lines);

    /** Stores the order and its lines, and takes their quantities out of the stock. */
    void insert(NewOrder order);

    Optional<OrderSummary> find(CustomerId customerId, OrderId orderId);
}

/** Stores and loads; decides nothing. Joins the transaction opened by JooqTransactionAdapter on the same DSLContext. */
@NullMarked
public final class SqlOrderRepository implements OrderRepositoryPort {

    private final DSLContext dsl;

    @Override
    public Optional<OrderId> findByIdempotencyKey(CustomerId customerId, IdempotencyKey key) {
        return dsl.select(Orders.ID)
                .from(Orders.TABLE)
                .where(Orders.CUSTOMER_ID.eq(customerId.value()))
                .and(Orders.IDEMPOTENCY_KEY.eq(key.value()))   // unique (customer_id, idempotency_key)
                .fetchOptional(record -> new OrderId(record.get(Orders.ID)));
    }

    @Override
    public StockSnapshot lockStock(List<OrderLine> lines) {
        List<String> productIds = lines.stream().map(line -> line.productId().value()).toList();
        Map<ProductId, Integer> quantities = dsl.select(Stock.PRODUCT_ID, Stock.QUANTITY)
                .from(Stock.TABLE)
                .where(Stock.PRODUCT_ID.in(productIds))
                .orderBy(Stock.PRODUCT_ID)   // every transaction locks in the same order: no deadlock
                .forUpdate()
                .fetchMap(record -> new ProductId(record.get(Stock.PRODUCT_ID)), record -> record.get(Stock.QUANTITY));
        Set<LocalDate> closedDays = dsl.select(ClosedDays.DAY).from(ClosedDays.TABLE).fetchSet(ClosedDays.DAY);
        return new StockSnapshot(quantities, closedDays);
    }

    // constructor, insert and find: plain mapping, no decision
}

/** The DSLContext is built with a ThreadLocalTransactionProvider: repositories sharing it join this transaction. */
@NullMarked
public final class JooqTransactionAdapter implements TransactionPort {

    private final DSLContext dsl;

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return dsl.transactionResult(work::get);
    }
}
```

## EX-06 — Inbound HTTP adapter: DTOs, parsing at the boundary, one error mapping (illustrated with Javalin)
Rules: HEXA-002, ARCH-004, ARCH-008, HEXA-005, CONS-005, PRAC-004, PRAC-006, PRAC-015, JAVA-004.

```java
@NullMarked
public final class PlaceOrderController {

    private final OrderUseCase orders;

    public void register(RoutesConfig routes) {
        routes.post("/api/v1/orders", this::placeOrder);
    }

    private void placeOrder(Context ctx) {
        CustomerId customerId = AuthenticatedCustomer.require(ctx);   // set by the auth filter, never from the body
        PlaceOrderCommand command = ctx.bodyAsClass(PlaceOrderRequest.class).toCommand(customerId);
        switch (orders.placeOrder(command)) {
            case PlaceOrderResult.Placed placed ->
                    ctx.status(HttpStatus.CREATED).json(PlaceOrderResponse.of(placed.orderId()));
            case PlaceOrderResult.AlreadyPlaced already ->
                    ctx.status(HttpStatus.OK).json(PlaceOrderResponse.of(already.orderId()));
            case PlaceOrderResult.Rejected rejected ->
                    HttpErrors.problem(ctx, HttpStatus.UNPROCESSABLE_CONTENT, rejected.reason().code(), null);
        }
    }
}

/** Fields are nullable: the client may omit them, and toCommand rejects what is missing. */
@NullMarked
@JsonIgnoreProperties(ignoreUnknown = true)   // a forged field such as customerId is dropped, never read
public record PlaceOrderRequest(@Nullable String idempotencyKey, @Nullable List<OrderLineRequest> lines) {

    /** Parses once, at the boundary; invalid input throws IllegalArgumentException, mapped to 400. */
    public PlaceOrderCommand toCommand(CustomerId customerId) {
        return new PlaceOrderCommand(customerId, IdempotencyKey.parse(required(idempotencyKey, "idempotencyKey")),
                required(lines, "lines").stream().map(OrderLineRequest::toOrderLine).toList());
    }
}

/** The single error mapping of the HTTP boundary (CONS-005), in the Problem Details format (ARCH-008). */
@NullMarked
public final class HttpErrors {

    public static void register(RoutesConfig routes) {
        routes.exception(IllegalArgumentException.class,
                (error, ctx) -> problem(ctx, HttpStatus.BAD_REQUEST, "invalid_request", error.getMessage()));
    }

    static void problem(Context ctx, HttpStatus status, String code, @Nullable String detail) {
        ctx.status(status)
                .json(new ProblemDetail(PROBLEM_TYPES + code, code, status.getCode(), detail))
                .contentType("application/problem+json");
    }
}
```

## EX-07 — Inbound LLM tool: identity bound by the server (illustrated with LangChain4j)
Rules: HEXA-002, ARCH-004, CONS-005, PRAC-006, PRAC-012, PRAC-015, LLMS-004.

The agent method takes the conversation key as `@MemoryId`; the server builds that key from the authenticated
caller. Tools receive it through `@ToolMemoryId`, so the model never supplies an identity. `ConversationKey` (a
record with `parse` and `toMemoryId`) is shared by the agent adapter and the tools, so it lives in a package of the
LLM technology that is neither inbound nor outbound (`adapter.llm`). What the model sends is parsed as untrusted
input: an invalid value is an expected result, not an exception. Unexpected exceptions are mapped once for all tools,
by the tool error handler of the composition root (EX-08), never by a `try`/`catch` in each tool method.

```java
@NullMarked
public final class OrderTools {

    private final OrderUseCase orders;

    @Tool("Returns the status and delivery date of one of the current customer's orders.")
    public OrderStatusPayload getOrderStatus(
            @ToolMemoryId String conversationKey,
            @P("Order number given by the customer") String orderNumber) {
        CustomerId customerId = ConversationKey.parse(conversationKey).customerId();
        return OrderId.tryParse(orderNumber)
                .map(orderId -> orders.findOrder(new OrderQuery(customerId, orderId))
                        .<OrderStatusPayload>map(OrderStatusPayload.Found::from)
                        .orElseGet(() -> new OrderStatusPayload.NotFound(orderNumber)))
                .orElseGet(() -> new OrderStatusPayload.InvalidOrderNumber(orderNumber));
    }
}

/** What the model reads: owned by the adapter, never a domain object. Each case has its own JSON shape (LLMS-004). */
@NullMarked
public sealed interface OrderStatusPayload {
    record Found(String orderNumber, String status, String deliveryDate) implements OrderStatusPayload {
        static Found from(OrderSummary order) {
            return new Found(order.id().value().toString(), order.status().code(), order.deliveryDate().toString());
        }
    }
    record NotFound(String unknownOrderNumber) implements OrderStatusPayload {}
    record InvalidOrderNumber(String invalidOrderNumber) implements OrderStatusPayload {}
}
```

## EX-08 — Composition root
Rules: ARCH-005, CONS-005, CONS-006, JAVA-008, JAVA-009.

```java
/** The only place that knows the concrete classes (ARCH-005). Configuration arrives already parsed (CONS-006). */
@NullMarked
public final class OrderModule {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrderModule.class);

    private final OrderUseCase orders;

    public OrderModule(DSLContext dsl, Clock shopClock) {
        this.orders = new OrderService(
                new SqlOrderRepository(dsl), new JooqTransactionAdapter(dsl), new OrderPolicy(shopClock));
    }

    public Javalin httpServer(Handler authentication) {
        List<HttpEndpoint> endpoints = List.of(new PlaceOrderController(orders)::register);
        return Javalin.create(config -> {
            config.routes.before(authentication);
            HttpErrors.register(config.routes);
            endpoints.forEach(endpoint -> endpoint.register(config.routes));
        });
    }

    /** Passed to AiServices.builder(...).tools(...), with hideToolError as toolExecutionErrorHandler. */
    public List<Object> llmTools() {
        return List.of(new OrderTools(orders));
    }

    /** The single error mapping of the tool boundary (CONS-005): the model reads a neutral text, the log the cause. */
    public static ToolErrorHandlerResult hideToolError(Throwable error, ToolErrorContext context) {
        String tool = context.toolExecutionRequest().name();
        LOGGER.error("Tool {} failed", tool, error);
        return ToolErrorHandlerResult.text("The tool " + tool + " failed. Tell the customer to try again later.");
    }
}
```

## EX-09 — Tests: domain without mocks, service with a hand-written fake, adapters through their framework
Rules: TEST-001, TEST-002, TEST-004, TEST-005, TEST-006, TEST-008, PRAC-010.

The compiled example also holds the repository test against a real database, with the concurrency test (two
simultaneous replays: one `Placed`, one `AlreadyPlaced`), and the HTTP test through a real call on port 0.

```java
class OrderServiceTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository(Map.of(KEYBOARD, 5));
    private final OrderService service = new OrderService(orders, new DirectTransactions(),
            new OrderPolicy(Clock.fixed(MONDAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)));

    @Test
    void shouldReturnTheSameOrderWhenTheCommandIsReplayed() {
        PlaceOrderCommand command = command(ALICE, "k-1", 1);

        PlaceOrderResult first = service.placeOrder(command);
        PlaceOrderResult replay = service.placeOrder(command);

        OrderId placedId = assertInstanceOf(PlaceOrderResult.Placed.class, first).orderId();
        assertEquals(new PlaceOrderResult.AlreadyPlaced(placedId), replay);
        assertEquals(1, orders.count());
    }
}

// Hand-written fakes are second implementations of the ports, in the test sources (PRAC-010).
/** Hand-written fake: runs the work directly, as a single-threaded test needs no isolation. */
final class DirectTransactions implements TransactionPort {
    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return work.get();
    }
}

/** Calls the tool through LangChain4j's executor: the test sees the parameter names and the JSON the model reads. */
class OrderToolsTest {

    @Test
    void shouldAnswerInvalidForAnOrderNumberThatIsNotAnIdentifier() {
        String json = getOrderStatus(ALICE, "my last order");

        assertEquals("{\"invalidOrderNumber\":\"my last order\"}", json);
    }

    private String getOrderStatus(CustomerId customer, String orderNumber) {
        ToolExecutionRequest request = ToolExecutionRequest.builder()
                .name("getOrderStatus")
                .arguments("{\"orderNumber\": \"" + orderNumber + "\"}")
                .build();
        String memoryId = new ConversationKey(customer, "conversation-1").toMemoryId();
        return new DefaultToolExecutor(tools, request).execute(request, memoryId);
    }
}
```

## EX-10 — Architecture test (illustrated with ArchUnit)
Rules: ARCH-001, HEXA-002, HEXA-003, ARCH-006, HEXA-004, TEST-003.

```java
@AnalyzeClasses(packages = "com.example.order", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainOnlyDependsOnTheJdk = classes()
            .that().resideInAPackage(DOMAIN)
            .should().onlyDependOnClassesThat().resideInAnyPackage(DOMAIN, "java..", "org.jspecify..")
            .because("ARCH-001: business rules use no framework and do no I/O");

    @ArchTest
    static final ArchRule inboundAdaptersOnlyCallUseCases = noClasses()
            .that().resideInAPackage(INBOUND)
            .should().dependOnClassesThat().resideInAnyPackage(OUTBOUND, PORTS)
            .because("HEXA-002: every entry point goes through a use case");

    // Also: application → domain only; outbound adapters never reach inbound adapters or use cases; adapters never
    // use services; adapter.llm depends on neither side; use cases are interfaces ending with "UseCase", ports with
    // "Port"; classes of the application root end with "Service".
}
```

## EX-11 — Aggregate: a business method that returns its event or throws a closed refusal
Rules: DOMN-002, DOMN-003, DOMN-004, ARCH-002, PRAC-012, JAVA-004, JAVA-008. Only with `architectures/ddd.md`.

```java
/** Aggregate root: changes only through its business methods, each of which returns the event it produces. */
@NullMarked
public final class Order {

    private final OrderId id;
    private final CustomerId customerId;
    private OrderStatus status;

    private Order(OrderId id, CustomerId customerId, OrderStatus status) {
        this.id = id;
        this.customerId = customerId;
        this.status = status;
    }

    /** A new order, once OrderPolicy has accepted it. */
    public static Order place(OrderId id, CustomerId customerId) {
        return new Order(id, customerId, OrderStatus.PLACED);
    }

    /** Rebuilds a stored order without applying the creation rules again. */
    public static Order restore(OrderId id, CustomerId customerId, OrderStatus status) {
        return new Order(id, customerId, status);
    }

    /** Cancels a placed order. @throws OrderNotCancellable when the order is no longer placed */
    public OrderCancelled cancel(Instant cancelledAt) {
        if (status != OrderStatus.PLACED) {
            throw new OrderNotCancellable(id, status);
        }
        status = OrderStatus.CANCELLED;
        return new OrderCancelled(id, customerId, cancelledAt);
    }
```

```java
/** Domain event: stored in the outbox in the same transaction as the order (ARCH-011). */
@NullMarked
public record OrderCancelled(OrderId orderId, CustomerId customerId, Instant cancelledAt) {}
```

```java
/** Every business rule an order can refuse: one closed hierarchy, mapped exhaustively at each inbound boundary. */
@NullMarked
public abstract sealed class OrderRuleViolation extends RuntimeException permits OrderNotCancellable {
```

The test needs no double: the aggregate is plain code (TEST-001).

```java
    @Test
    void shouldRefuseToCancelAnOrderThatIsNoLongerPlaced() {
        Order order = Order.restore(ORDER_ID, ALICE, OrderStatus.CANCELLED);

        OrderNotCancellable refused = assertThrows(OrderNotCancellable.class, () -> order.cancel(NOW));

        assertEquals(OrderStatus.CANCELLED, refused.status());
        assertEquals(OrderStatus.CANCELLED, order.status());
    }
```
