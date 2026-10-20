# Parking Lot

A low-level design of a parking lot: vehicles enter, get a spot and a ticket, and pay a fare on exit.

- **Language:** Java 21 (uses `List.removeLast()` and switch expressions)
- **Source:** [`src/`](src)

---

## 1. Requirements

### Functional
1. The lot has a fixed set of spots, each with a size: `SMALL` (compact), `MEDIUM` (regular), `LARGE` (oversized).
2. Vehicle types are `Motorbike` (small), `Car` (medium) and `Truck` (large). A vehicle can only use a spot of its own size.
3. On entry, a vehicle is assigned a free spot of its size and receives a `Ticket`. If none is free, entry is refused.
4. On exit, the ticket is redeemed: the spot is freed and the fare is returned.
5. Fare depends on:
   - vehicle size (base rate per minute: small 1, medium 2, large 3), and
   - peak hours (surcharge of 50%).
6. A ticket can be redeemed only once.

### Non-functional
- Park and unpark in O(1).
- Pricing rules can be added or changed without touching the lot.
- Safe to call from several entry/exit gates at once.

### Out of scope (stated assumptions)
Multiple floors, payment processing, reservations, a spot-nearest-to-entrance policy, a bike using a larger free spot.

---

## 2. Class overview

```
service/      ParkingLotService     Facade: enterVehicle(), exitVehicleAndGetFare()
parkinglot/   ParkingLot            Owns spots, allocation, vehicle -> spot map
parkingspot/  ParkingSpot (abstract) + CompactSpot, RegularSpot, OversizedSpot
vehicle/      Vehicle (interface) + Motorbike, Car, Truck; VehicleSize enum
ticket/       Ticket, TicketStatus (ACTIVE / EXPIRED)
fare/         FareStrategy (interface) + BaseFareStrategy, PeakHourFareStrategy; FareCalculator
```

Flow:

```
enterVehicle(v)  -> ParkingLot.parkVehicle(v) -> spot -> new Ticket(now, v, spot)
exitVehicleAndGetFare(t)
                 -> ParkingLot.unparkVehicle(t.vehicle) -> t.exitTime = now
                 -> t.expireTicket() -> FareCalculator.calculateFare(t)
```

---

## 3. Design decisions

| Decision | Why |
|---|---|
| **Facade** (`ParkingLotService`) | Callers use two methods; the lot (space) and the fare (money) stay separate and testable. |
| **Strategy + chain** for fares | New rules (weekend, discount, flat fee) are new classes, not edits to a big `if`. `FareCalculator` runs them in order, each receiving the running total. |
| **Ordered strategies (intentional)** | `BaseFareStrategy` must run before `PeakHourFareStrategy`, because peak multiplies the running total. The order is set where the calculator is built. Alternative: each strategy returns its own charge or multiplier and the calculator combines them (order-independent, a bit more code). |
| `EnumMap<VehicleSize, List<ParkingSpot>>` for free spots | Constant-time lookup and `removeLast()` / `add()` instead of scanning all spots. |
| `Map<Vehicle, ParkingSpot>` | Constant-time unpark, and catches "vehicle not parked" and "already parked". |
| `Vehicle` as an interface, size from the vehicle | The lot only reads `getVehicleSize()`; adding a vehicle type is one class. |
| Spot size check in `ParkingSpot.occupy` | The spot defends its own invariant, even though the lot already picks the right list. |
| `BigDecimal` for money | No floating-point error. |
| `TicketStatus` enum | A ticket cannot be redeemed twice; the second exit throws `IllegalStateException`. |
| Unpark before expiring the ticket | `unparkVehicle` can throw, so a failure doesn't leave a ticket burned with the vehicle still parked. |
| `null` from `enterVehicle` when full | Full is an expected outcome; an unknown vehicle on exit is a bug and throws. (`Optional<Ticket>` is a reasonable alternative.) |
| Peak hours use entry time only | Deliberate simplification. |

### Known simplifications
- `Car`, `Truck`, `Motorbike` repeat the plate, `equals` and `hashCode` (could be one abstract base class or a `VehicleType` enum).
- The three spot classes differ only by a constant size.
- `Ticket` has no ID; `LocalDateTime.now()` is called directly (inject a `Clock` for tests).
- Fare is per minute, so a stay under a minute is free; there is no rounding or minimum charge.
- A bike cannot use a free regular spot.

---

## 4. Thread safety

`parkVehicle` and `unparkVehicle` are `synchronized`. Both update two structures (`availableSpots`, `vehicleToSpot`) that must change together, and both do check-then-act (`containsKey` then `remove`, `isEmpty` then `removeLast`).

Safe without locks: `FareCalculator` and strategies (stateless, final fields), vehicles (immutable), the spot ID counter (`AtomicInteger`).

Treated as caller errors rather than guarded with CAS: two threads exiting the same vehicle or redeeming the same ticket. The second call throws.

**Scaling options** (sketched as comments in [`ParkingLot.java`](src/parkinglot/ParkingLot.java)):
- **A. Lock per size:** an `EnumMap<VehicleSize, Lock>`, with `vehicleToSpot` as a `ConcurrentHashMap` and `putIfAbsent` for the "already parked" check.
- **B. Lock-free:** `ConcurrentLinkedDeque` per size (`pollLast` claims a spot atomically) plus `ConcurrentHashMap`.

---

## 5. Interview tips

- **Clarify first (2-3 min):** vehicle types and sizes? Can a bike use a bigger spot? One floor or many? Fare model? Do several gates run concurrently?
- **Say the structure out loud:** entities (Vehicle, Spot, Ticket), then the lot, then fare, then the facade.
- **Name your patterns, briefly:** Strategy for fares, Facade for the entry point. Don't force more.
- **State simplifications before being asked:** "Peak is by entry time only, I can split by hour if you want."
- **Flag thread safety deliberately:** point at the exact check-then-act spots, say a single lock fixes it, and name per-size locks as the next step.
- **Keep the first version small.** Get enter/exit working end to end, then layer fares, then concurrency.
- **Prefer clear failure behavior:** decide what is an expected outcome (lot full) and what is a bug (unknown vehicle), and be consistent.
- **Naming:** lowercase packages, verbs for methods, constants in `UPPER_SNAKE_CASE`.

---

## 6. Likely interviewer questions

**Design**
1. How would you add a new vehicle type (e.g. a bus taking two spots)?
2. How would you support multiple floors? (A `Floor` owning spots; the lot picks a floor, e.g. nearest to the entrance.)
3. How would you let a bike use a free regular spot when compact spots are full? (A `SpotAllocationStrategy` that returns candidate sizes in order.)
4. Why `Vehicle` as an interface and not an abstract class? Would you change it?
5. Why is the facade separate from `ParkingLot`?

**Fares**
6. Add a weekend discount or a flat entry fee. (A new `FareStrategy`.)
7. Peak hours that span a stay (e.g. 09:50 to 12:00)? (Bill per time slice.)
8. Why does strategy order matter and how would you make it independent?
9. Per-hour billing with rounding up, a minimum charge, a daily cap?

**Concurrency**
10. What is not thread-safe today, and why? (Both collections; check-then-act in park and unpark.)
11. Why `synchronized` on the whole lot? What does it cost? How do you improve throughput?
12. Two gates, last free spot, two cars: what happens? (One gets it, one gets `null`.)
13. Same plate scanned twice at once? (Guard in `parkVehicle`.)

**Robustness / extension**
14. Lost ticket? Look up by plate via `vehicleToSpot`; charge a fee.
15. How would you test fare logic? (Inject a `Clock`; fixed entry and exit times.)
16. How would you persist state or expose this as a service?
17. Display "spots free per size"? (Counts from `availableSpots`; observer if pushing to a display.)

---

## 7. Possible improvements
- Abstract base class for vehicles; single `ParkingSpot` with a size parameter.
- Ticket ID and `Clock` injection.
- `SpotAllocationStrategy` (nearest, fallback to larger spots).
- Per-size locking or lock-free collections.
- Payment step and a `PAID` state separate from `EXPIRED`.
- Unit tests for fare strategies and concurrent park/unpark.
