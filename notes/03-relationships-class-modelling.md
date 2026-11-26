# 03 · Object Relationships & Class Modelling

## The 5 relationships (weakest → strongest)

| Relationship | Meaning | Lifetime | UML | Java shape |
|---|---|---|---|---|
| **Dependency** | *uses* temporarily | none | `A ┄┄> B` | B is a method param / local var |
| **Association** | *knows* | independent | `A ──> B` | B is a field |
| **Aggregation** | *has* (shared part) | part outlives whole | `A ◇── B` | B passed in from outside |
| **Composition** | *owns* (exclusive part) | part dies with whole | `A ◆── B` | B created inside A |
| **Inheritance** | *is-a* | — | `A ──▷ B` | `extends` |
| **Realization** | *implements* | — | `A ┄┄▷ I` | `implements` |

```java
class OrderService {                                              // dependency
    String print(Order o, InvoiceFormatter f) { return f.format(o); }  // used, not stored
}

class Invoice { private final Customer customer; }                // association

class Playlist {                                                  // aggregation
    private final List<Song> songs;
    Playlist(List<Song> songs) { this.songs = songs; }            // songs live in the library too
}

class Order {                                                     // composition
    private final List<OrderLine> lines = new ArrayList<>();
    void add(Product p, int qty) { lines.add(new OrderLine(p, qty)); }  // lines die with order
}
```
**Interview tip:** Aggregation vs composition = *"If I delete the parent, does the child still make sense?"*

**Multiplicity:** `1`, `0..1`, `*`, `1..*` → in Java: field, `Optional`/nullable, `List`/`Set`/`Map`.

---

## Class modelling recipe (do this out loud in interviews)

1. **Clarify requirements** (5 min) → list *functional* + *non-functional* (concurrency? scale? extensibility?).
2. **Nouns → candidate classes**, **verbs → methods**.
3. Separate **3 kinds of classes:**
   - **Entities** — have identity + lifecycle (`Booking`, `ParkingSpot`)
   - **Value objects** — defined by value, immutable (`Money`, `Address`, `TimeSlot`) → `record`
   - **Services / managers** — stateless-ish orchestration (`BookingService`, `PaymentProcessor`)
4. **Enums** for fixed sets (`SpotType`, `BookingStatus`, `SeatCategory`).
5. **Draw relationships** + multiplicities.
6. **Find what varies → interface** (pricing, payment, allocation, notification). That's where patterns go.
7. **Assign responsibilities** — data and the behaviour that guards it live together (Information Expert).
8. **Walk a use-case** end-to-end through the classes ("user books a seat…").
9. Talk **concurrency, extensibility, edge cases**.

### Skeleton (typical LLD layering)
```
model/      entities, value objects, enums      (Seat, Show, Booking, Money)
strategy/   interfaces + impls of what varies   (PricingStrategy, PaymentStrategy)
repository/ storage abstractions                (BookingRepository + InMemory impl)
service/    use-case orchestration              (BookingService)
exception/  domain exceptions                   (SeatUnavailableException)
Main/Demo   composition root + demo
```

### Example — Movie booking core model
```java
enum SeatStatus { AVAILABLE, LOCKED, BOOKED }
enum BookingStatus { PENDING, CONFIRMED, CANCELLED }

record Money(long paise) {}
class Movie   { final String id, title; final Duration length; }
class Screen  { final String id; final List<Seat> seats; }                  // composition
class Show    { final String id; final Movie movie; final Screen screen;    // association
                final Instant start; }
class Seat    { final String id; final SeatCategory category; }
class Booking { final String id; final User user; final Show show;
                final List<Seat> seats; BookingStatus status; Money amount; }

interface PricingStrategy { Money price(Show show, List<Seat> seats); }
interface PaymentGateway  { boolean charge(User u, Money m); }
```

---

## GRASP quick hits (responsibility assignment)
- **Information Expert** — give the method to the class that has the data.
- **Creator** — A creates B if A contains/aggregates B.
- **Controller** — a service class handles a use-case, not the UI.
- **Low coupling / High cohesion** — the scorecard for every decision.
- **Law of Demeter** — talk to friends, not strangers: avoid `a.getB().getC().doX()`.

---

### 🧠 Notebook box
```
dependency ┄> | association → | aggregation ◇ | composition ◆ | is-a ▷
Delete parent → child dies? composition : aggregation
Entity (id) | Value object (record) | Service (logic) | Enum (fixed set)
What varies → interface → pattern
Walk a use case through the classes before coding
```
