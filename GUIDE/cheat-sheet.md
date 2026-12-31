# Cheat sheet

## ZIO to Blood

| ZIO | Blood | Chapter |
|---|---|---|
| `ZIO[R, E, A]` | `-> A needs { R } fails { E }` | [3](3-effects.md) |
| `UIO[A]` | `-> A needs { ... }`, because Blood lists the clock and console too. Plain `-> A` is closer to an ordinary Scala function. | [3](3-effects.md) |
| `flatMap`, `for` | One line after another, with `?` | [3](3-effects.md) |
| `ZIO.foreach` | `for x in xs { ... }` | [3](3-effects.md) |
| `NonEmptyChunk` | `std.NonEmptyVec`, new in 0.0.26. `first` and `last` give you a value, not an `Option`. `from_vec` gives an empty list back as an `.Err`. | [1](1-reading-blood.md#what-looks-different) |
| `retry(Schedule...)` | `schedule.retry`, from the `schedule` package | [3](3-effects.md) |
| `ZIO.fail(e)` | `fail e` | [4](4-errors.md) |
| `orElseSucceed(x)` | `?? x` | [4](4-errors.md) |
| `either` | `try f()`, if `f` has only one error type | [4](4-errors.md#a-list-of-errors-isnt-a-type) |
| `catchAll` | `try { ... } catch { ... }` | [4](4-errors.md) |
| `trait` + `ZIO.serviceWithZIO` | `service`, called directly: `Greeter.greet(name)` | [5](5-layers.md) |
| `ZLayer` | `layer` | [5](5-layers.md) |
| `provide(a, b)` | `provide { A, B } { ... }` | [5](5-layers.md) |
| `acquireRelease`, `Scope` | `defer`, and `linear` types | [2](2-ownership.md) |
| `zipPar` | `all { ... }` | [6](6-concurrency.md) |
| `raceFirst` | `race { ... }` | [6](6-concurrency.md) |
| `race` | `race_ok { ... }` | [6](6-concurrency.md) |
| `timeoutFail` | `with_timeout(d) { ... }` | [6](6-concurrency.md) |
| `TestConsole` | `Stdio.Capture` | [7](7-testing.md) |
| `TestClock` | `Clock.Test` for reading the time, `Tasks.Deterministic` for sleeps and timeouts in tasks | [7](7-testing.md#testing-time) |
| `check(gen) { x => ... }` | `test "name" (seed: u64, mut t: std.Tape) { ... }` | [8](8-testing-advanced.md#property-tests) |
| `Gen[Any, A]` | A function that takes `mut t: std.Tape`, or `std.Draw` for a type | [8](8-testing-advanced.md#writing-your-own-generator) |
| `derives JsonCodec` | `@derive(std.Json)` | [9](9-deriving.md) |
| `Mirror`, `inline`, macros | `@deriver` and `quote { ... }` | [9](9-deriving.md#writing-your-own) |

## No direct equivalent

We looked for these in the 0.0.29 standard library and didn't find them.

| ZIO | What to do in Blood |
|---|---|
| Effects as values | Pass a closure straight to the function that runs it. |
| `Cause`, `catchAllDefect` | Put anything recoverable in `fails`. [Traps](4-errors.md#traps-are-not-defects) end the program. |
| `forkDaemon` | Start the task in an outer `scope`. No task outlives its scope. |
| `uninterruptible` | A `defer` is protected, but nothing else is. Ordinary code isn't interrupted, but sleeps, channels and network waits [can be](6-concurrency.md#cancelling-is-cooperative). |
| `FiberRef` | An ordinary parameter, or a service with no changing state. State inside a layer is shared by every task, not copied for each one. |
| `STM` | One `std.sync.Mutex` around all the state that changes together. |
| `Promise` | For one waiter, a `std.sync.Channel` with room for one value. For several, a `std.sync.WaitFlag` and a `Mutex` holding the value, because a channel gives each value to only one receiver. |
| `Hub` | One channel per subscriber. |
| `ZStream` | `for` loops, or a bounded `Channel` between two tasks. |

## Common errors

| Blood says | It usually means |
|---|---|
| `service_wiring` | Something is missing from `needs`, or from a test's `provide`. |
| `missing_provider` | A layer you provided needs another layer. |
| `unhandled_failure` | You forgot a `?`, or an error type is missing from `fails`. |
| `non_exhaustive_match` | A `match` or `catch` misses a case. |
| `live_view` | You changed something while a view was still looking at it. Finish with the view first, or `.clone()`. |
| `use_after_move` | You gave the value away. Borrow it, or `.clone()` it first. |
| `linear_not_consumed` | Something needs closing or joining. |
| `unsupported closure` | You stored a closure that captures something. |
