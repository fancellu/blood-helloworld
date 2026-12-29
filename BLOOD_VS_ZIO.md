<p align="center">
  <img src="docs/versus.png" width="100%" alt="Blood vs ZIO: the same R and E. One is a library, the other a language. ZIO[R, E, A] becomes -&gt; A needs { R } fails { E }.">
</p>

<p align="center">
  <a href="README.md">README</a> ·
  <a href="GUIDE/README.md"><b>Guide</b></a> ·
  <a href="zio/README.md">Side by side</a> ·
  <a href="GUIDE/cheat-sheet.md">Cheat sheet</a>
</p>

A quick overview. For the nitty-gritty, with tested code on both sides, see the [guide](GUIDE/README.md).

> I asked Gemini Neon to compare the two. This is its answer, with corrections checked against Blood 0.0.26 (29 December 2026). Section 5 was added later.

**Blood** (`anomalyco/blood`, built by former ZIO core contributor Kit Langton at Anomaly) is essentially the `ZIO[R, E, A]` mental model extracted from the JVM and baked directly into a native, zero-GC systems language. *(Note: this refers to Anomaly's Blood at `blood-lang.org`, not the unrelated one-person research compiler `jkindrix/blood` which focuses on `perform`/`resume` algebraic effects.)*

While **ZIO** has to encode capabilities, typed errors, and structured concurrency as a monadic library on top of Scala, **Blood** makes those exact concepts first-class compiler primitives with zero runtime boxing.

| Dimension | ZIO (Scala) | Blood (`anomalyco/blood`) |
| --- | --- | --- |
| **Form Factor** | Library & fiber runtime on JVM (plus JS/Native) | Standalone compiled systems language (LLVM + WASM) |
| **Effect Signature** | `ZIO[R, E, A]` (monadic wrapper type) | `-> A needs { R } fails { E }` (built-in function clauses) |
| **Dependency Wiring** | `ZLayer` + `.provide(...)` (graph checked at compile time, services looked up at run time) | `provide { ... }` blocks fully resolved at compile time |
| **Control Flow** | Monadic (`for`-comprehensions, `flatMap`, combinators) | Direct style (`?`, `??`, exhaustive `try { ... }`) |
| **Memory & Resources** | JVM Garbage Collector + runtime `Scope` (`acquireRelease`) | Compile-time ownership (no GC, no `'a` lifetimes) + linear types |
| **Concurrency** | Lightweight JVM fibers (`fork`, `zipPar`, `race`, `timeout`) | Lexically scoped tasks (`scope`, `fork`, `all`, `race`, `race_ok`, `with_timeout`) |
| **Deterministic Testing** | `ZIO Test` (`TestClock`, `TestRandom`, test fibers) | Swappable `Tasks.Deterministic` + `SimClock` for virtual time, built-in shrinking, model checking via the `verify` package |
| **Maturity** | Production-proven, massive JVM ecosystem | Early pre-alpha (`0.0.x`), breaking changes, experimental Windows support |

---

## Core Architectural Contrasts

### 1. Monadic Encoding vs. Language-Level Effect Clauses

ZIO achieves its three-channel discipline (`R` for environment, `E` for typed errors, `A` for success) by lifting computations into immutable data structures (`ZIO[R, E, A]`) that are later interpreted by a fiber runtime. That works remarkably well within Scala's type system, but you pay the "library tax": viral monadic types, `for`-comprehension boilerplate, separate sync vs. effectful code worlds, and heap allocation for effect chains.

Blood puts the three channels directly into ordinary function signatures:

* **Environment (`R`)** becomes `needs { std.sys.Fs, std.sys.Clock }`—a function literally cannot touch disk, network, or clock without declaring it.
* **Typed Errors (`E`)** becomes an exhaustive `fails { ... }` row propagated with `?`, defaulted with `??`, or handled with `try { ... } catch { ... }`.
* **Wiring (`ZLayer`)** becomes `provide { ... }`, which the compiler resolves statically at compile time rather than assembling a runtime service map.

You get ZIO's referential visibility of dependencies and failures while writing straightforward, direct-style code.

*More in the guide: [Effects](GUIDE/3-effects.md), [Errors and traps](GUIDE/4-errors.md), [Services and layers](GUIDE/5-layers.md).*

### 2. Runtime `Scope` & GC vs. Inferred Ownership & Linear Types

ZIO relies on the JVM's garbage collector for memory and tracks non-memory resources (file handles, sockets, background fibers) via `ZIO[Scope, E, A]`, ensuring finalizers run when a scope closes.

Blood removes the garbage collector entirely. It enforces Rust's "one writer or many readers" rule at compile time, but drops explicit `'a` lifetime annotations in favor of origin-inferred views (`view T`) and explicit call-site access markers (`f(x)` for read borrow, `f(mut x)` for mutable borrow, `f(move x)` for ownership transfer, though `move` can often be left out). For resources that cannot simply be dropped—such as file descriptors (`std.os.Fd`) or spawned `Task` handles—Blood uses **linear types** that the compiler forces you to consume exactly once (e.g., via `Task.join` or `Task.cancel`), preventing resource leaks along error paths without runtime finalizer registration.

*More in the guide: [Ownership](GUIDE/2-ownership.md).*

### 3. Structured Concurrency & Deterministic Simulation

This is where ZIO's DNA shows up most clearly in Blood. In ZIO, structured concurrency and `TestClock` let you test timeouts, retries, and races deterministically without sleeping in real time.

Blood treats the task scheduler itself as a typed capability (`needs { std.tasks.Tasks }`). Every concurrent block is lexically scoped (`scope`, `all`, `race`, `race_ok`, `with_timeout`), so child tasks cannot outlive their parent. In production, `main` provides `std.tasks.PoolTasks` (OS thread pool); in tests, you swap in `std.tasks.Tasks.Deterministic` and `std.tasks.SimClock`. Together these run virtual-time fibers in Blood's test VM, so a 30-second timeout or replica race doesn't wait in real time.

**Watch out:** if the test also provides a real service, such as the file system, `blood test` can run it natively instead, without a warning, unless you ask for the VM with `--engine vm`. Tasks then run one after another, so the first `race` arm can beat a shorter sleep. See [Testing time](GUIDE/7-testing.md#testing-time).

Blood also has more verification tools than ZIO Test:

* **Property tests** with shrinking are built into `blood test`.
* **Model checking** of finite state machines comes from the `verify` package.
* **Refinement types** (`type Percent = u64 where self <= 100`) are part of the language, but can trap at runtime.
* **Contracts** (`requires` / `ensures`) are checked while the program runs. They are not proofs.

*More in the guide: [Concurrency](GUIDE/6-concurrency.md), [Testing](GUIDE/7-testing.md), [Advanced testing](GUIDE/8-testing-advanced.md).*

### 4. Incremental Compilation & Ecosystem Trade-Offs

Scala/ZIO builds are notoriously heavy on compile times—especially with deep type-level derivations and `ZLayer` macro graphs—though you get the full weight of the JVM ecosystem (battle-tested HTTP, Kafka, JDBC, observability, and profiling tools) in return.

Blood is engineered around a query-backed incremental compiler and selective test runner (re-checking a one-line change in its own 3.6M-line codebase takes roughly 0.2s, and `blood test` only reruns tests affected by the change). It also takes a "batteries included" approach with built-in SQL, HTTP, native GPU UI, and compact WebAssembly output, while restricting `std.Unsafe` so third-party packages cannot quietly reach for raw pointers or host access.

The catch is maturity:

* **Blood is explicitly early pre-alpha**. There is no backward compatibility before 1.0, syntax shifts between `0.0.x` releases, the ownership checker still has known soundness gaps, its cryptography/TLS packages are unaudited, and Windows support is currently experimental.
* **ZIO 2** is a finished, stable production platform you can ship commercial services on today without betting on an unstable compiler.

### 5. Effects Are Not Values

This is the biggest change for a Scala FP dev. A `ZIO` is a description: you can store it in a `val`, pass it around, and add `.retry` before anything runs. In Blood, calling a function runs it. To retry, delay or repeat something, you pass a closure instead.

So dependencies and errors stay in the types, but effectful code is not referentially transparent.

*More in the guide: [Effects](GUIDE/3-effects.md).*

---

If you are building production systems today and want typed effects, resilient fiber concurrency, and JVM interoperability, ZIO remains the practical choice. Blood is best viewed right now as a compelling look at what happens when ZIO's effect-oriented philosophy is freed from JVM constraints and merged with Rust-class memory discipline—well worth experimenting with for prototypes, WASM workloads, or studying where typed-effect systems languages are headed, just nowhere near production-ready yet.