# 07 · LLD Interview Playbook (45–60 min)

## Timeline
| Min | Do | Say |
|---|---|---|
| 0–5 | **Clarify** scope, actors, use-cases, constraints | "Is it single building or multiple? Concurrent users? Payments in scope?" |
| 5–10 | **Entities + enums + relationships** | "Nouns: Lot, Floor, Spot, Vehicle, Ticket…" |
| 10–15 | **Find what varies** → interfaces/patterns | "Pricing and allocation will change → Strategy." |
| 15–40 | **Code** core classes + 1–2 main flows | Start with model, then service, then strategies |
| 40–50 | **Concurrency** + edge cases | "Race on spot allocation; I'll…" |
| 50–60 | **Extensions** + trade-offs | "Adding EV charging = new SpotType + strategy." |

## Questions to always ask
- Actors? (user, admin, system)
- Core use-cases — top 3 only
- Scale / **concurrent access**? (→ thread-safety section)
- Persistence in scope or in-memory OK?
- Payment / notification: real or interface stub?
- Failure cases: cancel, refund, timeout, full capacity

## Code order
1. `enum`s → 2. value `record`s → 3. entities → 4. interfaces for what varies → 5. one impl each → 6. service orchestrating use-case → 7. `Main` demo.

## What interviewers score
- [ ] Clear requirements & assumptions stated
- [ ] Right classes, right responsibilities (SRP), no god class
- [ ] Relationships correct (composition vs aggregation)
- [ ] Interfaces where change is likely (OCP + DIP)
- [ ] Patterns used **with a reason**, not sprinkled
- [ ] Thread safety identified & handled
- [ ] Edge cases + exceptions
- [ ] Runs / compiles / readable names
- [ ] Talks trade-offs (simplicity vs flexibility, coarse vs fine locks)

## Problem → typical patterns & concurrency hot-spot

| Problem | Patterns | Concurrency hot-spot |
|---|---|---|
| Parking lot | Strategy (allocation, pricing), Factory, Singleton/Facade | Two cars → same spot |
| Movie / BookMyShow | Strategy (pricing), Observer (notify), State (booking) | Same seat double-booked; lock expiry |
| Elevator | State, Strategy (scheduling), Observer | Requests queue from many floors |
| Vending machine / ATM | State, Chain of Resp. (cash) | Single user — mention anyway |
| Splitwise | Strategy (split type), Factory | Balance updates |
| Rate limiter | Strategy (token bucket / sliding window) | Per-user counters → CHM + atomic |
| LRU cache | Strategy (eviction), Decorator | `get` mutates order → lock |
| Logger | Singleton, Chain of Resp., Observer (sinks) | Async queue |
| Pub/Sub / Notification | Observer, Strategy (channel), Factory | Subscriber list → COWAL |
| Snake & Ladder / Chess / TicTacToe | Factory, Strategy (player/move), State | Turn-based — usually none |
| Library / Inventory | Repository, Observer (reservations) | Last copy borrowed twice |
| Food delivery / Cab | Strategy (matching, pricing), State (order), Observer | Driver assigned twice |

## Trade-off phrases
- "Coarse lock is simpler and correct; if contention shows up I'd move to per-seat locks."
- "I'm using an enum for state since transitions are few; with richer per-state behaviour I'd switch to the State pattern."
- "Singleton is convenient, but I'll inject it so it stays testable."
- "Keeping the repository in-memory behind an interface; swapping to a DB doesn't touch the service."

---

### 🧠 Notebook box
```
Clarify → Model → What varies → Code → Concurrency → Extend
enums → records → entities → interfaces → impl → service → main
Every pattern needs a "because"
Always name the race condition + your fix
```
