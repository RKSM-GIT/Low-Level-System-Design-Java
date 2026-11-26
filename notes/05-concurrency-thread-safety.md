# 05 · Thread Safety, Concurrency & Resource Management

> Thread-safety bugs need **shared + mutable + unsynchronised** state. Remove any one → safe.

## 0. The 3 problems you're fixing
| Problem | What goes wrong | Fix |
|---|---|---|
| **Atomicity** | `count++` = read-modify-write; check-then-act (`if free → book`) races | lock / atomic / CHM `compute` |
| **Visibility** | Thread B never sees A's write (CPU cache) | `volatile`, lock, atomic, `final` |
| **Ordering** | Reordering; half-built object seen | happens-before via lock / volatile / `final` |

---

## 1. ⭐ TEMPLATE — convert any LLD code to thread-safe (6 steps)

```
1. LIST shared state      → which fields are touched by >1 thread? (repos, maps, counters, status)
2. MAKE IMMUTABLE first   → final fields, records, unmodifiable lists. Immutable = free safety.
3. SWAP collections       → HashMap→ConcurrentHashMap, etc. (table §2)
4. FIND compound actions  → check-then-act, read-modify-write, multi-field invariants
5. PICK the tool          → single var: Atomic*  | single map key: CHM.compute
                            | multi-object invariant: lock (fine-grained > global)
6. LOCK hygiene           → smallest scope, fixed lock order, unlock in finally,
                            no I/O / callbacks while holding lock
```

**Say in interview:** *"Shared mutable state here is X. The race is check-then-act on Y. I'll make Z immutable, use a ConcurrentHashMap for the registry, and lock per-seat so different seats don't contend."*

---

## 2. Data structure swap table

| Single-threaded | Thread-safe replacement | When |
|---|---|---|
| `HashMap` | **`ConcurrentHashMap`** | Default for any shared map/registry |
| `TreeMap` | `ConcurrentSkipListMap` | Need sorted + concurrent |
| `HashSet` | `ConcurrentHashMap.newKeySet()` | Shared set |
| `ArrayList` (read-heavy) | **`CopyOnWriteArrayList`** | Observers/listeners — rare writes, many iterations |
| `ArrayList` (write-heavy) | `Collections.synchronizedList` + lock when iterating, or own lock | |
| `Queue` (producer/consumer) | **`LinkedBlockingQueue` / `ArrayBlockingQueue`** | `put()` / `take()` block |
| `Queue` (non-blocking) | `ConcurrentLinkedQueue` | Fast, no blocking |
| `PriorityQueue` | `PriorityBlockingQueue` | Scheduler / job queue |
| Delayed jobs | `DelayQueue`, `ScheduledExecutorService` | Seat-lock expiry, TTL |
| `int`/`long` counter | **`AtomicInteger` / `AtomicLong`** | IDs, counters |
| Hot counter (many writers) | `LongAdder` | Metrics; read rarely |
| Object ref swap | `AtomicReference<T>` | CAS on state |
| `boolean` flag | `volatile boolean` / `AtomicBoolean` | stop flag / once-only |

### ConcurrentHashMap — atomic methods (memorise)
```java
ConcurrentHashMap<String, Integer> m = new ConcurrentHashMap<>();
m.putIfAbsent(k, v);                                  // insert if missing
m.computeIfAbsent(k, key -> new ArrayList<>());       // lazy init, atomic
m.compute(k, (key, old) -> old == null ? 1 : old + 1);// atomic update
m.merge(k, 1, Integer::sum);                          // counter, atomic
m.remove(k, expectedV);  m.replace(k, oldV, newV);    // conditional (CAS-like)

// ❌ NOT atomic — race between get and put
if (!m.containsKey(k)) m.put(k, v);
```
> CHM: no `null` keys/values. Iteration is weakly consistent (no `ConcurrentModificationException`). Keep `compute` lambdas short — they hold a bin lock.

---

## 3. Lock choice table

| Tool | Use when | Notes |
|---|---|---|
| `synchronized` | Simple mutual exclusion, default choice | Auto-release, reentrant, can't timeout/interrupt |
| `ReentrantLock` | Need `tryLock`, timeout, interruptible, fairness, multiple `Condition`s | **Must** `unlock()` in `finally` |
| `ReentrantReadWriteLock` | Read-heavy, writes rare (catalog, config, search) | Many readers OR one writer |
| `StampedLock` | Read-very-heavy, perf-critical | Optimistic read; not reentrant (mention, rarely code) |
| `Semaphore` | Limit N concurrent users (pool, rate limit, N parking gates) | `acquire()` / `release()` |
| `CountDownLatch` | Wait for N tasks to finish once | Not reusable |
| `CyclicBarrier` | N threads meet at a point, repeatedly | |
| `volatile` | One variable, one writer or independent writes, visibility only | **No atomicity** for `x++` |
| `Atomic*` | Single variable atomic update (CAS) | Lock-free |

---

## 4. Syntax to memorise

### synchronized
```java
public synchronized void book() { ... }          // locks `this`
public static synchronized void f() { ... }      // locks Class object

private final Object lock = new Object();         // ✅ private lock (callers can't grab it)
void book() {
    synchronized (lock) { /* critical section */ }
}
```

### ReentrantLock
```java
private final ReentrantLock lock = new ReentrantLock();   // new ReentrantLock(true) = fair

void book() {
    lock.lock();
    try {
        // critical section
    } finally {
        lock.unlock();                // ALWAYS in finally
    }
}

boolean tryBook() throws InterruptedException {
    if (lock.tryLock(500, TimeUnit.MILLISECONDS)) {   // avoid deadlock / give up
        try { return doBook(); }
        finally { lock.unlock(); }
    }
    return false;                                       // couldn't get it → fail fast
}
```

### ReadWriteLock
```java
private final ReadWriteLock rw = new ReentrantReadWriteLock();
private final Map<String, Movie> catalog = new HashMap<>();

Movie get(String id) {
    rw.readLock().lock();
    try { return catalog.get(id); } finally { rw.readLock().unlock(); }
}
void add(Movie m) {
    rw.writeLock().lock();
    try { catalog.put(m.id(), m); } finally { rw.writeLock().unlock(); }
}
```

### Condition (wait / notify with ReentrantLock)
```java
private final Lock lock = new ReentrantLock();
private final Condition notEmpty = lock.newCondition();

T take() throws InterruptedException {
    lock.lock();
    try {
        while (queue.isEmpty()) notEmpty.await();   // ALWAYS while, never if (spurious wakeups)
        return queue.poll();
    } finally { lock.unlock(); }
}
void put(T t) {
    lock.lock();
    try { queue.add(t); notEmpty.signal(); } finally { lock.unlock(); }
}
// synchronized equivalent: while(cond) wait();  ...  notifyAll();
```

### Atomic + CAS loop
```java
private final AtomicLong idGen = new AtomicLong();
String nextId() { return "T" + idGen.incrementAndGet(); }

private final AtomicReference<SeatStatus> status = new AtomicReference<>(SeatStatus.AVAILABLE);
boolean lock() { return status.compareAndSet(SeatStatus.AVAILABLE, SeatStatus.LOCKED); } // atomic check-then-act
```

### Semaphore
```java
private final Semaphore slots = new Semaphore(10);   // 10 permits
void use() throws InterruptedException {
    slots.acquire();
    try { work(); } finally { slots.release(); }
}
```

### volatile + double-checked singleton
```java
private static volatile Lot instance;                // volatile is REQUIRED here
static Lot get() {
    if (instance == null) {
        synchronized (Lot.class) {
            if (instance == null) instance = new Lot();
        }
    }
    return instance;
}
// Simpler: enum singleton or holder idiom (see patterns notes)
```

---

## 5. Worked example — Seat booking: unsafe → safe

```java
// ❌ UNSAFE: check-then-act race. Two users both see AVAILABLE → double booking
class ShowSeats {
    private final Map<String, SeatStatus> seats = new HashMap<>();
    boolean book(String seatId) {
        if (seats.get(seatId) == SeatStatus.AVAILABLE) {
            seats.put(seatId, SeatStatus.BOOKED);
            return true;
        }
        return false;
    }
}
```

**v1 — coarse lock (correct, simple, low throughput)**
```java
synchronized boolean book(String seatId) { ...same body... }   // whole show locked
```

**v2 — atomic per key (one seat)**
```java
private final ConcurrentHashMap<String, SeatStatus> seats = new ConcurrentHashMap<>();
boolean book(String seatId) {
    return seats.replace(seatId, SeatStatus.AVAILABLE, SeatStatus.BOOKED);   // CAS
}
```

**v3 — multiple seats all-or-nothing (fine-grained locks + ordering)**
```java
class Seat {
    final String id;
    final ReentrantLock lock = new ReentrantLock();
    SeatStatus status = SeatStatus.AVAILABLE;      // guarded by lock
}

boolean bookAll(List<Seat> requested) {
    List<Seat> sorted = requested.stream()
            .sorted(Comparator.comparing(s -> s.id)).toList();   // FIXED ORDER → no deadlock
    List<Seat> locked = new ArrayList<>();
    try {
        for (Seat s : sorted) { s.lock.lock(); locked.add(s); }
        if (sorted.stream().anyMatch(s -> s.status != SeatStatus.AVAILABLE)) return false;
        sorted.forEach(s -> s.status = SeatStatus.BOOKED);
        return true;
    } finally {
        for (int i = locked.size() - 1; i >= 0; i--) locked.get(i).lock.unlock();
    }
}
```
> Real systems: temporary **LOCKED** state with expiry (`ScheduledExecutorService`) while payment runs; payment happens **outside** the lock.

---

## 6. Deadlock — 4 conditions & fixes
Mutual exclusion + Hold-and-wait + No preemption + **Circular wait** → deadlock.
- **Lock ordering** (sort by id) — kills circular wait ⭐
- **`tryLock(timeout)`** and back off
- **One lock** for the compound operation (coarser, simpler)
- Never call **alien code** (callbacks/observers/I/O) while holding a lock

Other liveness issues: **livelock** (keep retrying in sync → add jitter), **starvation** (fair lock).

---

## 7. Executors & resource management

```java
// Fixed pool for CPU work; virtual threads (Java 21) for blocking I/O
try (ExecutorService pool = Executors.newFixedThreadPool(4)) {          // Java 19+: AutoCloseable
    Future<Integer> f = pool.submit(() -> compute());
    int r = f.get(2, TimeUnit.SECONDS);
}   // close() = shutdown + wait

try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
    ex.submit(() -> callPaymentApi());
}

// Pre-19 shutdown pattern
pool.shutdown();
if (!pool.awaitTermination(5, TimeUnit.SECONDS)) pool.shutdownNow();

// Async pipeline
CompletableFuture.supplyAsync(() -> reserve(seats), pool)
        .thenApply(b -> pay(b))
        .thenAccept(b -> notify(b))
        .exceptionally(ex -> { release(seats); return null; });

// Scheduled (seat lock expiry, cleanup)
ScheduledExecutorService sch = Executors.newScheduledThreadPool(1);
sch.schedule(() -> releaseIfUnpaid(bookingId), 5, TimeUnit.MINUTES);
```

### Producer–consumer (memorise)
```java
BlockingQueue<Order> q = new LinkedBlockingQueue<>(100);   // bounded = backpressure
// producer
q.put(order);              // blocks if full
// consumer
Order o = q.take();        // blocks if empty
```

### Resource management rules
- **try-with-resources** for anything `AutoCloseable` (files, connections, executors, locks wrapped in a helper).
- **Bound everything**: pool sizes, queue capacity, timeouts on `get`/`tryLock`/HTTP.
- **Pools** for expensive objects (DB connections → `Semaphore` or `BlockingQueue` of connections).
- **Restore interrupt**: `catch (InterruptedException e) { Thread.currentThread().interrupt(); }`
- Clean up **ThreadLocal** (`remove()`) in pools; unsubscribe observers.

---

## 8. Pitfalls checklist
- [ ] `volatile int x; x++` — **not atomic**
- [ ] `synchronizedList` iteration without `synchronized(list)` → CME
- [ ] CHM `get` then `put` → race; use `compute`/`merge`/`putIfAbsent`
- [ ] Locking on `this`/`String` literal/boxed `Integer` → use `private final Object lock`
- [ ] Different locks guard the same field → no protection
- [ ] Holding a lock during I/O / payment / observer callback
- [ ] `if (cond) wait()` → must be `while`
- [ ] Publishing `this` from constructor (starting thread / registering listener in ctor)
- [ ] Forgetting `unlock()` in `finally`
- [ ] Unbounded queue / thread pool (`newCachedThreadPool` under load)

---

### 🧠 Notebook box
```
Unsafe = shared + mutable + unsynchronised. Kill one.
Order of preference: immutable > confined > concurrent collection/atomic > lock
HashMap→CHM | List(observers)→COWAL | Queue→BlockingQueue | count→AtomicLong
check-then-act → CHM.compute / replace(k,old,new) / AtomicReference.CAS / lock
synchronized = default | ReentrantLock = tryLock/timeout/Condition | RWLock = read-heavy
lock(); try { } finally { unlock(); }
Multi-lock → sort by id. while(!cond) await(). Never I/O inside lock.
Executors: bounded, try-with-resources, virtual threads for I/O (21)
```
