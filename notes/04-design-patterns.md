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
abstract class Dialog {
    abstract Button createButton();                  // factory method
    void render() { createButton().draw(); }
}
class WindowsDialog extends Dialog { Button createButton() { return new WinButton(); } }

// Abstract Factory — family of related objects
interface UiFactory { Button button(); Checkbox checkbox(); }
```

---

## 3. Observer (Pub/Sub)
**Problem:** subject must notify many dependents without knowing them. **Solves:** loose coupling, add listeners without editing subject.

```java
interface StockObserver { void onPrice(String sym, double price); }

class StockTicker {
    private final List<StockObserver> observers = new CopyOnWriteArrayList<>(); // thread-safe iteration
    void subscribe(StockObserver o)   { observers.add(o); }
    void unsubscribe(StockObserver o) { observers.remove(o); }
    void setPrice(String sym, double p) {
        for (StockObserver o : observers) o.onPrice(sym, p);    // push model
    }
}
ticker.subscribe((s, p) -> System.out.println(s + "=" + p));
```
**Use in LLD:** notifications (booking confirmed → email/SMS/push), auction bids, elevator display, waitlist.
**Gotchas:** memory leaks (forgot unsubscribe), slow observer blocks others (→ async executor), ordering not guaranteed.

---

## 4. Decorator
**Problem:** add optional features in any combination without N×M subclasses. **Solves:** OCP + composition.

```java
interface Coffee { double cost(); String desc(); }

class Espresso implements Coffee {
    public double cost() { return 100; }  public String desc() { return "Espresso"; }
}

abstract class CoffeeDecorator implements Coffee {           // IS-A Coffee and HAS-A Coffee
    protected final Coffee inner;
    CoffeeDecorator(Coffee c) { inner = c; }
}
class Milk extends CoffeeDecorator {
    Milk(Coffee c) { super(c); }
    public double cost() { return inner.cost() + 20; }
    public String desc() { return inner.desc() + ", milk"; }
}
class Caramel extends CoffeeDecorator { ... + 30 ... }

Coffee c = new Caramel(new Milk(new Espresso()));   // 150, "Espresso, milk, caramel"
```
**Java's own:** `new BufferedReader(new InputStreamReader(System.in))`, `Collections.synchronizedList(list)`.
**Use in LLD:** pizza/coffee toppings, add-ons on bookings, logging/caching/retry wrappers around a service.

> Decorator vs Proxy: same shape. Decorator **adds** behaviour; Proxy **controls access** (lazy, auth, remote, cache).

---

## 5. State
**Problem:** giant `switch(state)` in every method; illegal transitions slip through. **Solves:** each state is a class owning its transitions.

```java
interface VendingState {
    default void insertCoin(VendingMachine m)  { throw new IllegalStateException("not allowed"); }
    default void selectItem(VendingMachine m, String code) { throw new IllegalStateException("not allowed"); }
    default void dispense(VendingMachine m)    { throw new IllegalStateException("not allowed"); }
}

class IdleState implements VendingState {
    public void insertCoin(VendingMachine m) { m.setState(new HasCoinState()); }
}
class HasCoinState implements VendingState {
    public void selectItem(VendingMachine m, String code) { m.select(code); m.setState(new DispensingState()); }
}
class DispensingState implements VendingState {
    public void dispense(VendingMachine m) { m.release(); m.setState(new IdleState()); }
}

class VendingMachine {                      // "Context"
    private VendingState state = new IdleState();
    void setState(VendingState s) { state = s; }
    void insertCoin() { state.insertCoin(this); }   // delegate
    void select(String c) { state.selectItem(this, c); }
    ...
}
```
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
| **Builder** | Many optional params | `User.builder().name("a").age(3).build()` |
| **Facade** | One simple entry to subsystems | `BookingFacade.book(...)` calls seat, payment, notify |
| **Chain of Responsibility** | Pass request along handlers | ATM cash dispenser 2000→500→100, logging levels, approval flow |
| **Command** | Action as object (undo/queue) | Text editor undo, remote control |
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
Strategy  → swap algorithm         (interface + impls, injected)
Factory   → hide new / switch      (Map<Type, Supplier> for OCP)
Observer  → 1 event, N listeners   (CopyOnWriteArrayList)
Decorator → wrap & add, same iface (new A(new B(new C())))
State     → state object does the  (context delegates; states set next)
            transition
Strategy≈State shape; Decorator≈Proxy shape — know the intent difference
```
