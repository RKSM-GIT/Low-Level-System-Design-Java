# LLD / OOD Revision Notes (Java)

Quick-revision notes for low-level design interviews. Each file ends with a **🧠 Notebook box**. Copy those boxes into your notebook first, then add code snippets you keep forgetting.

| # | Topic | Read when |
|---|---|---|
| 01 | [SOLID: the problem each one solves](01-solid.md) | Always first |
| 02 | [Composition vs inheritance, interfaces, DIP wiring](02-composition-abstraction.md) | Before modelling |
| 03 | [Object relationships & class modelling recipe](03-relationships-class-modelling.md) | Before any problem |
| 04 | [Patterns: Strategy, Factory, Observer, Decorator, State, Builder (+ bonus)](04-design-patterns.md) | Before coding |
| 05 | [Thread safety, concurrency, resource management + **conversion template**](05-concurrency-thread-safety.md) | Before every round ⭐ |
| 06 | [Extensibility & testability](06-extensibility-testability.md) | For follow-up questions |
| 07 | [Interview playbook: timeline, checklist, problem → pattern map](07-interview-playbook.md) | Night before |

## 1-page mega summary
```
SOLID      S 1 reason | O add class | L child = parent | I small ifaces | D inject interfaces
DESIGN     composition > inheritance; what varies → interface; concretes in main/factory
MODEL      enums → records(values) → entities(id) → interfaces → services
RELATION   dependency ┄> association → aggregation ◇ composition ◆ inheritance ▷
PATTERNS   Strategy(swap algo) Factory(choose+build) Observer(1→N) Decorator(wrap+add) State(self-transition) Builder(optional params)
THREADS    shared+mutable+unsync = bug | immutable > CHM/atomic > lock
           HashMap→CHM  list(listeners)→COWAL  queue→BlockingQueue  counter→AtomicLong
           check-then-act → compute / replace(k,old,new) / CAS / lock
           lock(); try{} finally{unlock();} | multi-lock: sort by id | while(!c) await()
TEST       inject Clock/Random/Executor; fakes over mocks; latch-start concurrency test
INTERVIEW  clarify → model → vary → code → concurrency → extend
```
