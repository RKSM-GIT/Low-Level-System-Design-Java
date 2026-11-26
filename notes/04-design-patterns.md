# 04 · Design Patterns — Strategy · Factory · Observer · Decorator · State (+ bonus)

> Patterns are **named solutions to "what varies?"**. Name the variation first, then the pattern.

| Pattern | Type | What varies | One-liner |
|---|---|---|---|
| **Strategy** | Behavioural | An algorithm | Swap *how* something is done |
| **Factory** | Creational | Which class to create | Hide `new` behind a method |
| **Observer** | Behavioural | Who reacts to an event | Publish → many subscribers |
| **Decorator** | Structural | Add-on responsibilities | Wrap to add behaviour, same interface |
| **State** | Behavioural | Behaviour by current state | Object changes class-like behaviour as state changes |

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

## 2. Factory (Simple Factory → Factory Method → Abstract Factory)
**Problem:** client code full of `new ConcreteX()` + `switch` on type. **Solves:** creation in one place; client depends on interface.

```java
// Simple factory (most common in interviews)
class PaymentFactory {
    static PaymentMethod create(PaymentType type) {
        return switch (type) {
            case UPI  -> new UpiPayment();
            case CARD -> new CardPayment();
            case WALLET -> new WalletPayment();
        };
    }
}

// Registry factory — OCP-friendly (no switch to edit)
class PaymentRegistry {
    private final Map<PaymentType, Supplier<PaymentMethod>> map = new EnumMap<>(PaymentType.class);
    void register(PaymentType t, Supplier<PaymentMethod> s) { map.put(t, s); }
    PaymentMethod create(PaymentType t) { return map.get(t).get(); }
}

// Factory Method — subclass decides what to create
abstract class ReportJob {
    protected abstract ReportExporter createExporter();      // factory method
    void run(Report r) { createExporter().export(r); }       // shared flow
}
class PdfReportJob extends ReportJob { protected ReportExporter createExporter() { return new PdfExporter(); } }
class CsvReportJob extends ReportJob { protected ReportExporter createExporter() { return new CsvExporter(); } }

// Abstract Factory — family of objects that must match each other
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
**Problem:** add retry, caching, logging, metrics in any combination without a subclass per combo. **Solves:** OCP + composition.

```java
interface PaymentGateway { PaymentResult charge(PaymentRequest req); }

class StripeGateway implements PaymentGateway { ... }          // real work

abstract class GatewayDecorator implements PaymentGateway {    // IS-A gateway and HAS-A gateway
    protected final PaymentGateway inner;
    GatewayDecorator(PaymentGateway inner) { this.inner = inner; }
}
class RetryingGateway extends GatewayDecorator {
    RetryingGateway(PaymentGateway g) { super(g); }
    public PaymentResult charge(PaymentRequest req) {
        for (int attempt = 1; ; attempt++) {
            try { return inner.charge(req); }                  // same idempotency key each try
            catch (TransientException e) { if (attempt == 3) throw e; }
        }
    }
}
class LoggingGateway extends GatewayDecorator {
    LoggingGateway(PaymentGateway g) { super(g); }
    public PaymentResult charge(PaymentRequest req) {
        log.info("charging {}", req.orderId());
        PaymentResult r = inner.charge(req);
        log.info("result {}", r.status());
        return r;
    }
}

PaymentGateway gateway = new LoggingGateway(new RetryingGateway(new StripeGateway()));
// order matters: this logs once; swap the wrappers to log every attempt
```
**Java's own:** `new BufferedReader(new InputStreamReader(socket.getInputStream()))`, `Collections.synchronizedList(list)`.
**Use in LLD:** retry/cache/log/rate-limit wrappers around a service or repository, add-on charges on a booking.

> Decorator vs Proxy: same shape. Decorator **adds** behaviour; Proxy **controls access** (lazy, auth, remote, cache).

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

## Bonus (often appear in LLD rounds)

| Pattern | When | Java hint |
|---|---|---|
| **Singleton** | One instance (ParkingLot, config) | `enum Lot { INSTANCE; }` or holder idiom. Mention: hurts testability → prefer DI |
| **Builder** | Many optional params | `HttpRequest.newBuilder().uri(url).timeout(t).build()` |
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
Factory   → hide new / switch      (payment method by type)
Observer  → 1 event, N listeners   (order placed → mail, stock)
Decorator → wrap & add, same iface (Logging(Retrying(Stripe)))
State     → state object decides   (order: created→paid→shipped)
Strategy≈State shape; Decorator≈Proxy shape — know the intent difference
```
