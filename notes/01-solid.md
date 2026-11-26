# 01 · SOLID: the problem each one solves

> One line to remember: **SOLID = keep change local.** Each principle stops one kind of change from spreading.

| | Principle | Problem it solves | Smell that tells you it's broken |
|---|---|---|---|
| **S** | Single Responsibility | One class changes for many reasons → every edit risks unrelated features | Class name has "And"/"Manager"; 500+ lines; many imports |
| **O** | Open/Closed | Adding a feature means editing tested code | `if/else` or `switch` on a type that grows every release |
| **L** | Liskov Substitution | An implementation breaks code written against the parent type | `instanceof` checks, `UnsupportedOperationException` |
| **I** | Interface Segregation | Classes forced to implement methods they can't support | Empty or throwing implementations |
| **D** | Dependency Inversion | Business logic glued to low-level details → can't swap or test | `new PostgresPersistence()` inside a service |

Running example: an **order system**.

---

## S: Single Responsibility
"A class should have **one reason to change**" (one actor/stakeholder).

```java
// ❌ 3 reasons to change: tax rules, DB schema, email template
class OrderService {
    Money total(Order o)    { ... }   // finance team
    void save(Order o)      { ... }   // DB team
    void emailReceipt(Order o) { ... } // marketing team
}

// ✅ split by reason to change
class PriceCalculator { Money total(Order o) { ... } }
class OrderRepository { void save(Order o) { ... } }
class ReceiptMailer   { void send(Order o) { ... } }
// OrderService now only coordinates these three
```

## O: Open/Closed
**Open for extension, closed for modification.** Add behaviour by adding a class, not editing one.

```java
// ❌ every new payment method edits tested checkout code
void pay(PaymentType type, Money amount) {
    switch (type) {
        case CARD -> chargeCard(amount);
        case UPI  -> collectUpi(amount);
        // + WALLET, NET_BANKING, BNPL ...
    }
}

// ✅ new payment method = new class
interface PaymentMethod { void pay(Money amount); }
class CardPayment implements PaymentMethod { ... }
class UpiPayment  implements PaymentMethod { ... }

class Checkout {
    void pay(PaymentMethod method, Money amount) { method.pay(amount); }   // never changes
}
```

## L: Liskov Substitution
**Any implementation must work wherever the parent type is expected**, without the caller knowing which one it got.
Don't demand more, don't promise less, don't throw surprises.

```java
interface Persistence {
    void connectionInit();
    void save(Order order);
}

class PostgresPersistence implements Persistence {
    public void connectionInit() { /* open JDBC connection pool */ }
    public void save(Order o)    { /* INSERT ... */ }
}
class MongoPersistence implements Persistence {
    public void connectionInit() { /* create MongoClient */ }
    public void save(Order o)    { /* insertOne(...) */ }
}

// ❌ nothing to connect to, yet forced to implement it
class InMemoryPersistence implements Persistence {
    private final Map<String, Order> orders = new HashMap<>();
    public void connectionInit() { throw new UnsupportedOperationException(); }
    public void save(Order o)    { orders.put(o.id(), o); }
}

// Caller trusts the contract...
void start(Persistence p, Order o) {
    p.connectionInit();     // 💥 crashes only for InMemoryPersistence
    p.save(o);
}
```
Bad "fixes":
- `if (!(p instanceof InMemoryPersistence)) p.connectionInit();` → caller now knows subtypes, breaks OCP too.
- Empty `connectionInit() {}` → no crash, but the interface still lies. The real problem is the **interface design** → ISP.

**Same trap in the JDK:** `List.of(1, 2).add(3)` throws `UnsupportedOperationException`.

## I: Interface Segregation
**No class should be forced to implement what it doesn't need.** Split the fat interface by capability. This fixes the LSP break above.

```java
interface Persistence { void save(Order order); }        // every store can do this
interface Connectable { void connectionInit(); }          // only remote stores

class PostgresPersistence implements Persistence, Connectable { ... }
class MongoPersistence    implements Persistence, Connectable { ... }
class InMemoryPersistence implements Persistence {        // ✅ no fake method
    private final Map<String, Order> orders = new HashMap<>();
    public void save(Order o) { orders.put(o.id(), o); }
}

// Setup code knows the concrete type, so it connects what needs connecting
var db = new PostgresPersistence();
db.connectionInit();
var orderService = new OrderService(db);   // service only sees Persistence
```
Now every `Persistence` is truly substitutable (L ✅), and no one carries dead methods (I ✅).

## D: Dependency Inversion
1. High-level modules depend on **abstractions**, not concretions.
2. The abstraction is shaped by the **high-level** side (business logic says what it needs).

```java
// ❌ business logic welded to Postgres: can't switch DB, can't test without one
class OrderService {
    private final PostgresPersistence store = new PostgresPersistence();
}

// ✅ depend on the interface, inject through the constructor
class OrderService {
    private final Persistence store;
    OrderService(Persistence store) { this.store = store; }
    void place(Order o) { store.save(o); }
}
// prod: new OrderService(connectedPostgres)
// test: new OrderService(new InMemoryPersistence())
```

> DIP (principle) ≠ DI (technique: pass deps in) ≠ IoC container (Spring does the wiring).

---

### 🧠 Notebook box
```
S → 1 reason to change       OrderService → Calculator | Repository | Mailer
O → add class, don't edit    switch(paymentType) → PaymentMethod impls
L → impl usable as parent    InMemory.connectionInit() throws = broken
I → split by capability      Persistence + Connectable
D → depend on interface      new OrderService(Persistence)
Chain: LSP shows the break → ISP fixes the design → DIP makes it swappable
```

**Interview line:** "I'll keep storage behind `Persistence`, with `Connectable` separate, so in-memory and Postgres are both truly substitutable and the service is testable."
