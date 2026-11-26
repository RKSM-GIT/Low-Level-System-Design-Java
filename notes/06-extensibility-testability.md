# 06 · Extensibility & Testability

> Same root cause: **hard-wired dependencies**. Fix one, you usually fix both.

## Extensibility — "how do I add X without touching Y?"

| Change request | Design that makes it a *new class*, not an edit |
|---|---|
| New pricing / fee rule | `PricingStrategy` (Strategy) |
| New payment method | `PaymentMethod` + Factory/registry |
| New notification channel | `NotificationSender` + Observer |
| Add retry / caching / logging | Decorator |
| New lifecycle state | State classes / enum transitions |
| New vehicle / product type | Interface/abstract base + factory, enum for size |
| New storage (DB vs memory) | `Repository` interface |
| Pre/post processing steps | Chain of Responsibility / Decorator |

### Extension points checklist
- [ ] Every "**what varies**" sits behind an **interface**
- [ ] No `switch`/`instanceof` on types in business logic (only in the factory, if anywhere)
- [ ] Concretes created in **one place** (composition root / factory)
- [ ] Config over code: rates, limits, sizes come from constructor/config, not literals
- [ ] Enums for closed sets; interfaces for open sets
- [ ] Don't over-engineer: add abstraction where change is **likely** (YAGNI)

```java
// Closed set → enum           Open set → interface
enum SpotSize { SMALL, MEDIUM, LARGE }     interface SpotAllocationStrategy { ... }
```

---

## Testability — "can I unit-test this without a DB, network, clock, or threads?"

### What kills testability
| Killer | Fix |
|---|---|
| `new` of collaborators inside class | Constructor injection of interfaces |
| `static` calls / Singletons (`Db.getInstance()`) | Inject the instance; singleton only in wiring |
| `LocalDateTime.now()`, `Math.random()`, `UUID.randomUUID()` | Inject `java.time.Clock`, `Random`, `IdGenerator` |
| Hidden I/O (print/file/HTTP) in logic | Push I/O to edges; logic returns values |
| Huge methods doing many things | SRP — small pure functions |
| Threads created inside logic | Inject `Executor` (use direct/same-thread one in tests) |

```java
class ParkingService {
    private final SpotRepository repo;
    private final PricingStrategy pricing;
    private final Clock clock;                       // java.time.Clock
    ParkingService(SpotRepository r, PricingStrategy p, Clock c) { repo = r; pricing = p; clock = c; }

    Ticket park(Vehicle v) {
        Spot s = repo.findFree(v.size()).orElseThrow(() -> new NoSpotException(v));
        return new Ticket(v, s, Instant.now(clock));  // deterministic in tests
    }
}
```

### Test with fakes (no framework needed)
```java
@Test
void chargesTwoHours() {
    Clock fixed = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);
    var svc = new ParkingService(new InMemorySpotRepo(10), new HourlyPricing(20), fixed);
    ...
    assertEquals(40, fee);
}
```
With Mockito: `var repo = mock(SpotRepository.class); when(repo.findFree(any())).thenReturn(Optional.of(spot)); verify(notifier).send(any());`

**Test doubles:** Dummy (unused) · Stub (canned answer) · Fake (working light impl, e.g. in-memory repo) · Mock (verifies calls) · Spy (real + record).

### Testing concurrent code (mention in interview)
```java
int N = 100;
var ex = Executors.newFixedThreadPool(16);
var start = new CountDownLatch(1);
var success = new AtomicInteger();
for (int i = 0; i < N; i++) ex.submit(() -> {
    start.await();                         // all threads start together
    if (show.book("A1")) success.incrementAndGet();
    return null;
});
start.countDown();
ex.shutdown(); ex.awaitTermination(5, TimeUnit.SECONDS);
assertEquals(1, success.get());           // exactly one winner
```

---

## Maintainability as complexity grows — heuristics
- **High cohesion, low coupling** — the one metric to judge every split.
- **Depend in one direction**: service → domain → (nothing). Domain never imports infra.
- **Small interfaces at boundaries**, rich objects inside.
- **Fail fast**: validate in constructors; domain exceptions (`SeatUnavailableException`), not `return null`.
- **Immutable by default**; mutable only where state truly changes.
- **Names = domain language** (`allocateSpot`, not `process`).
- **No god class**: if `XManager` has 15 methods → split by use-case.
- **Rule of three**: abstract after the 3rd duplication, not the 1st.

---

### 🧠 Notebook box
```
Extensible: what varies → interface; concretes in one place; enum=closed, interface=open
Testable: inject deps (incl. Clock, Random, Executor); no statics/new in logic
Doubles: dummy, stub, fake, mock, spy
Concurrency test: latch start + N threads + assert exactly one winner
Cohesion ↑ Coupling ↓ — judge every split by this
```
