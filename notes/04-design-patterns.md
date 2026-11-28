# 04 · Design Patterns — Strategy · Factory · Observer · Decorator · State · Builder (+ bonus)

> Patterns are **named solutions to "what varies?"**. Name the variation first, then the pattern.

| Pattern | Type | What varies | One-liner |
|---|---|---|---|
| **Strategy** | Behavioural | An algorithm | Swap *how* something is done |
| **Factory** | Creational | Which class to use | One place to choose and build |
| **Observer** | Behavioural | Who reacts to an event | Publish → many subscribers |
| **Decorator** | Structural | Add-on responsibilities | Wrap to add behaviour, same interface |
| **State** | Behavioural | Behaviour by current state | Object changes class-like behaviour as state changes |
| **Builder** | Creational | Which optional parts an object has | Set step by step, then `build()` |

---

## 1. Strategy
**Problem:** `if/else` over algorithms (pricing, payment, allocation, sorting). **Solves:** OCP, testability.

```java
interface PricingStrategy { double price(Ticket t); }

class HourlyPricing implements PricingStrategy {
    public double price(Ticket t) { return Math.ceil(t.hours()) * 20; }
}
class WeekendPricing implements PricingStrategy {
    public double price(Ticket t) { return Math.ceil(t.hours()) * 30; }
}

class ParkingLot {
    private PricingStrategy pricing;                        // composed
    ParkingLot(PricingStrategy p) { pricing = p; }
    void setPricing(PricingStrategy p) { pricing = p; }      // runtime swap
    double checkout(Ticket t) { return pricing.price(t); }
}
// Lambdas work too (functional interface):
new ParkingLot(t -> 50.0);
```
**Use in LLD:** parking spot allocation, fare calc, payment method, ride matching, eviction (LRU/LFU).

---

## 2. Factory
**Strategy = *how* to do it. Factory = *which one* to use and how to build it.** The factory hands out strategies.

### Do I even need one?
```java
// NO factory needed: chosen once at startup, built in one place → just inject
var orderService = new OrderService(new PostgresPersistence(dataSource));
```
Add a factory when:
1. The choice depends on **runtime data** (request, DB row, per-tenant config)
2. **Several callers** need the same choice
3. Construction is **non-trivial** (keys, clients, wrappers)

(1 + 2 or 1 + 3 is where it clearly pays off.)

### Real example: multiple payment providers
Each order stores the provider it was paid with. A refund **must** go to that same provider, so it can't be fixed at startup.

```java
// ❌ strategies exist, but who picks one? Every caller does.
class CheckoutService {
    void pay(Order o) {
        PaymentGateway g = switch (o.provider()) {
            case RAZORPAY -> new LoggingGateway(new RetryingGateway(
                    new RazorpayGateway(config.razorpayKey(), config.razorpaySecret(), http)));
            case STRIPE   -> new LoggingGateway(new RetryingGateway(
                    new StripeGateway(config.stripeKey(), http)));
        };
        g.charge(o.toPaymentRequest());
    }
}
class RefundService     { /* same switch, copied */ }
class ReconciliationJob { /* copied again... and someone forgot the retry wrapper */ }
```

```java
// ✅ factory: selection + construction live in ONE place
class PaymentGatewayFactory {
    private final Map<Provider, PaymentGateway> gateways = new EnumMap<>(Provider.class);

    PaymentGatewayFactory(Config config, HttpClient http) {
        gateways.put(Provider.RAZORPAY, wrap(
                new RazorpayGateway(config.razorpayKey(), config.razorpaySecret(), http)));
        gateways.put(Provider.STRIPE, wrap(
                new StripeGateway(config.stripeKey(), http)));
    }
    private PaymentGateway wrap(PaymentGateway g) {
        return new LoggingGateway(new RetryingGateway(g));
    }
    PaymentGateway forProvider(Provider p) {
        PaymentGateway g = gateways.get(p);
        if (g == null) throw new IllegalArgumentException("Unsupported provider: " + p);
        return g;
    }
}

class CheckoutService {
    private final PaymentGatewayFactory factory;               // injected
    CheckoutService(PaymentGatewayFactory factory) { this.factory = factory; }
    void pay(Order o) { factory.forProvider(o.provider()).charge(o.toPaymentRequest()); }
}
class RefundService {
    private final PaymentGatewayFactory factory;
    RefundService(PaymentGatewayFactory factory) { this.factory = factory; }
    void refund(Order o) { factory.forProvider(o.provider()).refund(o.transactionId()); }
}
```

| Change | Without factory | With factory |
|---|---|---|
| Add PayPal | Edit 3 callers | New class + enum value + 1 `put` |
| Provider needs a new setting | Edit 3 callers | Edit factory |
| Callers know about | Every concrete + its secrets | Factory + `PaymentGateway` |

> Gateways here are stateless → build once, reuse. Need a **new** object per call? Store `Supplier<T>` in the map.
> In Spring, an injected `Map<String, PaymentGateway>` does this job.
> For fakes in tests, make the factory an interface (or let its constructor accept the map).

**Interview line:** "Strategy removes the `if/else` from the behaviour; the factory stops the `if/else` for *choosing* the strategy from spreading across services."

### Variants (know the difference)
```java
// Simple factory: one method with a switch. Often enough in interviews.
class ExporterFactory {
    static ReportExporter create(Format f) {
        return switch (f) { case PDF -> new PdfExporter(); case CSV -> new CsvExporter(); };
    }
}

// Factory Method: subclass decides what to create, parent owns the flow
abstract class ReportJob {
    protected abstract ReportExporter createExporter();      // factory method
    void run(Report r) { createExporter().export(r); }       // shared flow
}
class PdfReportJob extends ReportJob {
    protected ReportExporter createExporter() { return new PdfExporter(); }
}

// Abstract Factory: family of objects that must match each other
interface CloudFactory { FileStorage storage(); MessageQueue queue(); }
class AwsFactory implements CloudFactory { ... }     // S3 + SQS
class GcpFactory implements CloudFactory { ... }     // Cloud Storage + Pub/Sub
```

---

## 3. Observer (Pub/Sub)
**Problem:** subject must notify many dependents without knowing them. **Solves:** loose coupling, add listeners without editing subject.

```java
interface OrderListener { void onPlaced(Order order); }

class OrderService {
    private final List<OrderListener> listeners = new CopyOnWriteArrayList<>(); // thread-safe iteration
    void subscribe(OrderListener l)   { listeners.add(l); }
    void unsubscribe(OrderListener l) { listeners.remove(l); }

    void place(Order order) {
        // save order ...
        for (OrderListener l : listeners) l.onPlaced(order);       // push model
    }
}
orders.subscribe(inventory::reserve);
orders.subscribe(emailService::sendConfirmation);
orders.subscribe(analytics::track);     // new reaction = no change in OrderService
```
**Use in LLD:** notifications (booking confirmed → email/SMS/push), auction bids, elevator display, waitlist.
**Gotchas:** memory leaks (forgot unsubscribe), slow observer blocks others (→ async executor), ordering not guaranteed.

---

## 4. Decorator
**Problem:** add retry, logging, rate limiting, caching to a class **without editing it** and without a subclass per combination. **Solves:** OCP + SRP via composition.

### Without it
```java
// ❌ A: everything inside the gateway → mixed responsibilities, repeated in every provider
class StripeGateway implements PaymentGateway {
    public PaymentResult charge(PaymentRequest req) {
        log.info(...);                      // logging
        for (int i = 0; i < 3; i++) {       // retry
            ... actual Stripe call ...      // the only Stripe-specific part
        }
    }
}   // Razorpay copies the same logging + retry

// ❌ B: inheritance → one class per combination, per provider
class LoggingStripeGateway extends StripeGateway {}
class RetryingStripeGateway extends StripeGateway {}
class LoggingRetryingStripeGateway extends StripeGateway {}   // ...same again for Razorpay
```

### With it
```java
interface PaymentGateway {
    PaymentResult charge(PaymentRequest req);
    void refund(String transactionId);
}
class StripeGateway implements PaymentGateway { ... }          // only Stripe logic

abstract class GatewayDecorator implements PaymentGateway {    // IS-A gateway and HAS-A gateway
    protected final PaymentGateway inner;
    protected GatewayDecorator(PaymentGateway inner) { this.inner = inner; }
    // forward everything by default; subclasses override only what they enhance
    public PaymentResult charge(PaymentRequest req) { return inner.charge(req); }
    public void refund(String txnId) { inner.refund(txnId); }
}

class RetryingGateway extends GatewayDecorator {
    RetryingGateway(PaymentGateway g) { super(g); }
    @Override public PaymentResult charge(PaymentRequest req) {
        for (int attempt = 1; ; attempt++) {
            try { return inner.charge(req); }                  // same idempotency key each try
            catch (TransientException e) { if (attempt == 3) throw e; }
        }
    }
}
class LoggingGateway extends GatewayDecorator {
    LoggingGateway(PaymentGateway g) { super(g); }
    @Override public PaymentResult charge(PaymentRequest req) {
        log.info("charging " + req.orderId());                 // before
        PaymentResult result = inner.charge(req);              // delegate
        log.info("result " + result.status());                 // after
        return result;
    }
}
class RateLimitedGateway extends GatewayDecorator {
    private final Semaphore permits = new Semaphore(10);       // max 10 calls in flight
    RateLimitedGateway(PaymentGateway g) { super(g); }
    @Override public PaymentResult charge(PaymentRequest req) {
        if (!permits.tryAcquire()) throw new GatewayBusyException();
        try { return inner.charge(req); }
        finally { permits.release(); }
    }
}

// stack what you need, per provider, in the factory / composition root
PaymentGateway stripe   = new LoggingGateway(new RetryingGateway(new StripeGateway()));
PaymentGateway razorpay = new LoggingGateway(new RateLimitedGateway(new RazorpayGateway()));
```

**Call flow (outside → in):** `Logging → Retrying → Stripe`, result travels back out.

| Order | Behaviour |
|---|---|
| `Logging(Retrying(Stripe))` | Logs **once** per payment |
| `Retrying(Logging(Stripe))` | Logs **every attempt** |

**Why it wins:** N features = N classes that work with **every** provider. Add metrics = 1 new class, 0 edits. Each is unit-testable with a fake `inner`.

- **Java's own:** `new BufferedReader(new InputStreamReader(socket.getInputStream()))`, `Collections.synchronizedList(list)`.
- **Use in LLD:** retry/cache/log/rate-limit around a service or repository; add-on charges (tax, convenience fee) on a price calculator.
- **Skip it** when there is one fixed behaviour that never combines. Costs: many small objects, order bugs, deeper stack traces.
- **vs Proxy:** same shape. Decorator **adds** behaviour; Proxy **controls access** (lazy load, auth, remote).
- **vs Strategy:** strategy **replaces** the core algorithm; decorator **wraps around** it.

---

## 5. State
**Problem:** giant `switch(state)` in every method; illegal transitions slip through. **Solves:** each state is a class owning its transitions.

```java
interface OrderState {
    default void pay(Order o)    { throw new IllegalStateException("can't pay now"); }
    default void ship(Order o)   { throw new IllegalStateException("can't ship now"); }
    default void cancel(Order o) { throw new IllegalStateException("can't cancel now"); }
}

class CreatedState implements OrderState {
    @Override public void pay(Order o)    { o.setState(new PaidState()); }
    @Override public void cancel(Order o) { o.setState(new CancelledState()); }
}
class PaidState implements OrderState {
    @Override public void ship(Order o)   { o.setState(new ShippedState()); }
    @Override public void cancel(Order o) { o.refund(); o.setState(new CancelledState()); }
}
class ShippedState   implements OrderState {}     // nothing more allowed
class CancelledState implements OrderState {}

class Order {                                      // "Context"
    private OrderState state = new CreatedState();
    void setState(OrderState s) { state = s; }
    void pay()    { state.pay(this); }             // delegate
    void ship()   { state.ship(this); }
    void cancel() { state.cancel(this); }
    void refund() { ... }
}
```
Note how `cancel()` behaves differently per state (refund only after payment), with no `switch`.

**Lite version (often enough in interviews):** enum with allowed transitions.
```java
enum BookingStatus {
    PENDING, CONFIRMED, CANCELLED;
    boolean canMoveTo(BookingStatus next) {
        return switch (this) {
            case PENDING   -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == CANCELLED;
            case CANCELLED -> false;
        };
    }
}
```
**Use in LLD:** vending machine, ATM, elevator, order/booking lifecycle, traffic light, document workflow.
> State vs Strategy: same structure. **Strategy** chosen by client, doesn't know others. **State** changes *itself*, states know transitions.

---

## 6. Builder
**Problem:** many parameters, several optional, same types side by side. **Solves:** readable creation, validation in one place, immutable result.

```java
// ❌ which String is which? what are null and 30? swapping two Strings still compiles
new PaymentRequest("ord_91", 49900, "INR", null, 30);
```

```java
public final class PaymentRequest {
    private final String orderId;           // required
    private final long amountPaise;         // required
    private final String currency;          // optional, has default
    private final String callbackUrl;       // optional
    private final Duration timeout;         // optional, has default

    private PaymentRequest(Builder b) {     // only the builder can create it
        orderId = b.orderId;   amountPaise = b.amountPaise;
        currency = b.currency; callbackUrl = b.callbackUrl; timeout = b.timeout;
    }
    public static Builder builder(String orderId, long amountPaise) {   // required up front
        return new Builder(orderId, amountPaise);
    }
    public String orderId() { return orderId; }          // getters only, no setters

    public static final class Builder {
        private final String orderId;
        private final long amountPaise;
        private String currency = "INR";                 // defaults
        private String callbackUrl;
        private Duration timeout = Duration.ofSeconds(30);

        private Builder(String orderId, long amountPaise) {
            this.orderId = orderId;
            this.amountPaise = amountPaise;
        }
        public Builder currency(String c)    { currency = c;    return this; }   // return this → chaining
        public Builder callbackUrl(String u) { callbackUrl = u; return this; }
        public Builder timeout(Duration t)   { timeout = t;     return this; }

        public PaymentRequest build() {                  // validate before the object exists
            Objects.requireNonNull(orderId, "orderId");
            if (amountPaise <= 0) throw new IllegalArgumentException("amount must be positive");
            return new PaymentRequest(this);
        }
    }
}

// usage
PaymentRequest req = PaymentRequest.builder("ord_91", 49900)
        .callbackUrl("https://shop.example/payments/callback")
        .timeout(Duration.ofSeconds(10))
        .build();
```
- **Java's own:** `HttpRequest.newBuilder().uri(uri).timeout(t).build()`. Lombok: `@Builder`.
- **Use in LLD:** requests, search filters, notification messages, config objects.
- **Thread safety:** built object is immutable → safe to share. The builder is **not** → don't share it.
- **Skip it** for ≤ 3–4 required fields → constructor or `record`.
- **Builder vs Factory:** factory decides **which** class; builder assembles **one** complex object step by step.

---

## Bonus (often appear in LLD rounds)

| Pattern | When | Java hint |
|---|---|---|
| **Singleton** | One instance (ParkingLot, config) | `enum Lot { INSTANCE; }` or holder idiom. Mention: hurts testability → prefer DI |
| **Facade** | One simple entry to subsystems | `BookingFacade.book(...)` calls seat, payment, notify |
| **Chain of Responsibility** | Pass request along handlers | ATM cash dispenser 2000→500→100, logging levels, approval flow |
| **Command** | Action as object (undo/queue) | Text editor undo, job queue |
| **Template Method** | Fixed skeleton, variable steps | abstract `process()` calling abstract hooks |
| **Adapter** | Make incompatible API fit | Wrap 3rd-party payment SDK to `PaymentGateway` |

```java
// Thread-safe lazy singleton (holder idiom) — memorise
class Config {
    private Config() {}
    private static class Holder { static final Config INSTANCE = new Config(); }
    static Config get() { return Holder.INSTANCE; }   // JVM class-init is thread-safe
}
```

---

### 🧠 Notebook box
```
Strategy  → swap algorithm         (pricing rules)
Factory   → choose+build in 1 place (gateway by order.provider)
            use when: runtime choice, many callers, complex build
Observer  → 1 event, N listeners   (order placed → mail, stock)
Decorator → wrap & add, same iface (Logging(Retrying(Stripe)))
            outer runs first; order changes behaviour
State     → state object decides   (order: created→paid→shipped)
Builder   → many optional params   (builder(required).opt().build())
Strategy≈State shape; Decorator≈Proxy shape — know the intent difference
```
