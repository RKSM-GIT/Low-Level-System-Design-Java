# 02 · Composition vs Inheritance · Interfaces & Abstraction

## Composition vs Inheritance

| | Inheritance (`is-a`) | Composition (`has-a`) |
|---|---|---|
| Coupling | Tight — child sees parent internals | Loose — talk via interface |
| Binding | Compile time | Runtime (swap the part) |
| Reuse | White-box | Black-box |
| Risk | Fragile base class, deep trees, combinatorial explosion | More small classes / wiring |

**Rule: favour composition. Use inheritance only when ALL true:**
1. Genuine `is-a` that passes **Liskov**.
2. Parent is designed for extension (or `abstract`).
3. You want to reuse the *contract and* most of the behaviour.

### Combinatorial explosion: notifications
Channels (Email, SMS, Push) × delivery policy (instant, scheduled, batched).
```java
// ❌ inheritance: every combination is a class (3 × 3 = 9, and growing)
class EmailNotification {}
class ScheduledEmailNotification extends EmailNotification {}
class BatchedSmsNotification extends SmsNotification {}  // ...

// ✅ composition: two independent parts → 3 + 3 classes
interface Channel        { void send(Message m); }              // Email, Sms, Push
interface DeliveryPolicy { void deliver(Message m, Channel c); } // Instant, Scheduled, Batched

class Notifier {
    private final Channel channel;                  // has-a
    private DeliveryPolicy policy;
    Notifier(Channel c, DeliveryPolicy p) { channel = c; policy = p; }
    void notify(Message m) { policy.deliver(m, channel); }      // delegation
    void setPolicy(DeliveryPolicy p) { policy = p; }            // swap at runtime
}
```

### Fragile base class: double audit logs
```java
class OrderRepository {
    void save(Order o)           { /* INSERT */ }
    void saveAll(List<Order> os) { os.forEach(this::save); }    // internal detail
}
class AuditedOrderRepository extends OrderRepository {
    @Override void save(Order o)           { audit(o); super.save(o); }
    @Override void saveAll(List<Order> os) { os.forEach(this::audit); super.saveAll(os); }
}   // ❌ saveAll → super.saveAll → this.save → every order audited TWICE
```
Fix: make `OrderRepository` an interface and **wrap** it (composition). The wrapper no longer depends on how the other class calls itself.

**Same mistake in the JDK:** `Stack extends Vector` (so you can insert into the middle of a stack), `Properties extends Hashtable`.

---

## Interface vs Abstract class (Java 8+)

| | `interface` | `abstract class` |
|---|---|---|
| State (fields) | Only `static final` constants | Instance fields ✅ |
| Constructor | ❌ | ✅ |
| Multiple | Class implements many | Extends one |
| Methods | abstract, `default`, `static`, `private` | anything |
| Use for | **Capability / contract** ("can do") | **Shared base + template** ("is a kind of") |

```java
interface PaymentGateway { PaymentResult charge(Money amount, String orderId); }   // contract

abstract class HttpPaymentGateway implements PaymentGateway {     // shared state + template
    protected final HttpClient http;
    protected HttpPaymentGateway(HttpClient http) { this.http = http; }

    public final PaymentResult charge(Money amount, String orderId) {   // fixed skeleton
        HttpRequest req = buildRequest(amount, orderId);
        return parse(sendWithRetry(req));
    }
    protected abstract HttpRequest buildRequest(Money amount, String orderId);
    protected abstract PaymentResult parse(HttpResponse<String> res);
    private HttpResponse<String> sendWithRetry(HttpRequest req) { ... }  // shared code
}
class RazorpayGateway extends HttpPaymentGateway { ... }
class StripeGateway   extends HttpPaymentGateway { ... }
```
**Default:** start with an interface. Add an abstract base *behind* it only if implementations duplicate code.

---

## Abstraction & Encapsulation (the basics they will poke)
- **Encapsulation** = hide *state*; expose *behaviour*. `private` fields, no setters by default, validate in constructor.
- **Abstraction** = hide *how*; expose *what*. Callers use `PaymentGateway`, not the Razorpay SDK.
- **Polymorphism** = one call, many behaviours (`method overriding` → runtime; `overloading` → compile time).

```java
// Tell, don't ask
// ❌ if (wallet.getBalance() >= amt) wallet.setBalance(wallet.getBalance() - amt);
// ✅
wallet.debit(amt);   // wallet guards its own invariant (balance never negative)
```

### Immutability (cheap thread safety + fewer bugs)
```java
public record Money(long paise, String currency) {      // records = immutable value objects
    public Money { if (paise < 0) throw new IllegalArgumentException(); }
    public Money plus(Money o) { return new Money(paise + o.paise, currency); }
}
// Pre-records: final class, private final fields, no setters, defensive copies of mutable fields
```

---

## Dependency Inversion in practice — wiring
```java
// Interfaces at the boundaries
interface NotificationSender { void send(String to, String msg); }
interface TimeSource { Instant now(); }           // even time! → testable

class BookingService {
    private final SeatRepository seats;
    private final NotificationSender notifier;
    private final TimeSource clock;
    BookingService(SeatRepository s, NotificationSender n, TimeSource c) { seats = s; notifier = n; clock = c; }
}

// Composition root (main / factory) is the ONLY place that knows concretes
var svc = new BookingService(new InMemorySeatRepo(), new SmsSender(), Instant::now);
```

---

### 🧠 Notebook box
```
Composition > inheritance   (unless true is-a + LSP holds)
Inheritance → N×M classes; composition → N+M
Interface = capability; abstract class = shared state/template
Tell, don't ask. Fields private final. Records for values.
Concretes only in main()/factory  ("composition root")
```
