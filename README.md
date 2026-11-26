# Low-Level System Design in Java

A growing collection of low-level design (LLD) problems implemented in Java, built for practice and curiosity. Each problem is a small, self-contained project that focuses on clean object-oriented modelling, common design patterns and sensible trade-offs.

Each project folder has its own `README.md` covering the requirements, class design, design decisions, thread-safety notes and possible extensions.

## Revision notes

Quick-revision theory notes (SOLID, patterns, class modelling, thread safety, interview playbook) live in [notes/](notes). Start with [notes/README.md](notes/README.md).

## Problems

| Problem | Highlights | Patterns |
|---|---|---|
| [Parking Lot](parking-lot) | Spot allocation by vehicle size, ticketing, fare calculation, thread safety | Strategy, Facade |

New problems are added regularly.

## Layout

```
<problem-name>/
  README.md     requirements, design, trade-offs
  src/          Java source
notes/          theory notes for quick revision
extra/          notes and prompt templates
```

## Running

Each project is a plain IntelliJ IDEA Java project and needs **JDK 21 or newer**. Open the project folder in your IDE, or compile from the command line:

```bash
cd parking-lot
javac -d out $(find src -name "*.java")
```
