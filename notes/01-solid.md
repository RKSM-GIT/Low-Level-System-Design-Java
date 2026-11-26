# 01 · SOLID — the problem each one solves

> One line to remember: **SOLID = keep change local.** Each principle stops one kind of change from spreading.

| | Principle | Problem it solves | Smell that tells you it's broken |
|---|---|---|---|
| **S** | Single Responsibility | One class changes for many reasons → every edit risks unrelated features | Class name has "And"/"Manager"; 500+ lines; many imports |
| **O** | Open/Closed | Adding a feature means editing tested code | `if/else` or `switch` on a type that grows every release |
| **L** | Liskov Substitution | Subclass breaks code written for the parent | `instanceof` checks, overrides that throw `UnsupportedOperationException` |
| **I** | Interface Segregation | Clients forced to depend on methods they don't use | Empty / dummy implementations |
| **D** | Dependency Inversion | High-level logic glued to low-level details → can't swap or test | `new MySqlRepo()` inside business class |

---

## S — Single Responsibility
"A class should have **one reason to change**" (one actor/stakeholder).

```java
// ❌ 3 reasons to change: pricing rules, DB, email format
class InvoiceService {
    double total(Invoice i) { ... }
    void save(Invoice i)    { ... }   // DB
    void email(Invoice i)   { ... }   // SMTP
}

// ✅ split by reason
class InvoiceCalculator { double total(Invoice i) { ... } }
class InvoiceRepository { void save(Invoice i) { ... } }
class InvoiceMailer     { void send(Invoice i) { ... } }
```

## O — Open/Closed
**Open for extension, closed for modification.** Add new behaviour by adding a class, not editing one.

```java
// ❌ every new vehicle edits this method
double fee(Vehicle v) {
    switch (v.type()) { case CAR: return 20; case BIKE: return 10; /* + TRUCK... */ }
}

// ✅ polymorphism / strategy
interface PricingStrategy { double fee(Ticket t); }
class HourlyPricing implements PricingStrategy { ... }
class FlatPricing   implements PricingStrategy { ... }   // new rule = new class
```

## L — Liskov Substitution
**Subtype must honour the parent's contract**: don't strengthen preconditions, don't weaken postconditions, don't throw new exceptions.

```java
// ❌ classic: Square extends Rectangle
class Rectangle { void setW(int w); void setH(int h); }
class Square extends Rectangle { void setW(int w){ this.w = this.h = w; } } // breaks area = w*h

// ❌ Bird.fly() but Penguin can't fly → throws
// ✅ model capability separately
interface Bird {}
interface Flyable { void fly(); }
class Sparrow implements Bird, Flyable { ... }
class Penguin implements Bird { ... }
```
**Test:** "Can I pass the child anywhere the parent is expected *without the caller knowing*?"

## I — Interface Segregation
Many small **role interfaces** > one fat interface.

```java
// ❌
interface Machine { void print(); void scan(); void fax(); }
class BasicPrinter implements Machine { void fax(){ throw new UnsupportedOperationException(); } }

// ✅
interface Printer { void print(); }
interface Scanner { void scan(); }
class BasicPrinter implements Printer { ... }
class Mfp implements Printer, Scanner { ... }
```

## D — Dependency Inversion
1. High-level modules depend on **abstractions**, not concretions.
2. Abstraction is owned by the **high-level** side (the policy defines what it needs).

```java
// ❌
class OrderService { private final MySqlOrderRepo repo = new MySqlOrderRepo(); }

// ✅ depend on interface, inject via constructor
interface OrderRepository { void save(Order o); }
class OrderService {
    private final OrderRepository repo;
    OrderService(OrderRepository repo) { this.repo = repo; }   // constructor injection
}
// prod: new OrderService(new MySqlOrderRepo())
// test: new OrderService(new InMemoryOrderRepo())
```

> DIP (principle) ≠ DI (technique: pass deps in) ≠ IoC container (Spring does the wiring).

---

### 🧠 Notebook box
```
S → 1 reason to change        (split by actor)
O → add class, don't edit     (strategy / polymorphism)
L → child usable as parent    (no surprise exceptions)
I → small role interfaces     (no dummy methods)
D → depend on interface,      (constructor injection)
    inject the concrete
```

**Interview line:** "I'll keep `X` behind an interface so a new `Y` is just a new class — that's OCP via DIP, and it lets me unit-test with a fake."
