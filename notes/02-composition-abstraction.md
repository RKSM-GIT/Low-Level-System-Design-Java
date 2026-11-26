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

### Combinatorial explosion example
```java
// ❌ inheritance: every combo is a class
class Duck {}  class FlyingQuackingDuck extends Duck {}  class RubberSqueakDuck extends Duck {} ...

// ✅ composition: behaviours are parts → N + M classes, not N × M
interface FlyBehavior   { void fly(); }
interface QuackBehavior { void quack(); }

class Duck {
    private FlyBehavior fly;               // has-a
    private final QuackBehavior quack;
    Duck(FlyBehavior f, QuackBehavior q) { fly = f; quack = q; }
    void performFly() { fly.fly(); }       // delegation
    void setFly(FlyBehavior f) { fly = f; } // swap at runtime
}
```

### Fragile base class
```java
class CountingSet<E> extends HashSet<E> {
    int count;
    @Override public boolean add(E e)  { count++; return super.add(e); }
    @Override public boolean addAll(Collection<? extends E> c) { count += c.size(); return super.addAll(c); }
}   // ❌ HashSet.addAll calls add() → double count. Fix: wrap a Set (composition) and forward.
```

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
interface PaymentMethod { boolean pay(double amt); }          // contract

abstract class Vehicle {                                       // shared state + template
    protected final String plate;
    protected Vehicle(String plate) { this.plate = plate; }
    abstract VehicleSize size();
}
```
**Default:** start with an interface. Add an abstract base *behind* it only if implementations duplicate code.

---

## Abstraction & Encapsulation (the basics they will poke)
- **Encapsulation** = hide *state*; expose *behaviour*. `private` fields, no setters by default, validate in constructor.
- **Abstraction** = hide *how*; expose *what*. Callers use `PaymentMethod`, not `RazorpayClient`.
- **Polymorphism** = one call, many behaviours (`method overriding` → runtime; `overloading` → compile time).

```java
// Tell, don't ask
// ❌ if (account.getBalance() >= amt) account.setBalance(account.getBalance() - amt);
// ✅
account.withdraw(amt);   // object guards its own invariant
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
