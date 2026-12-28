# 3. Effects

In ZIO, an effect is a value that describes work. In Blood, there is no such value: **calling a function does the work**.

| | ZIO | Blood |
|---|---|---|
| Signature | `def f(x: A): ZIO[R, E, B]` | `fn f(x: A) -> B needs { R } fails { E }` |
| Sequencing | `for` / `flatMap` | One line after another |
| Calling `f(x)` | Builds a description | Runs it |

## No `for`, no `foreach`

```rust
// Blood
pub fn greet_all(names: Vec<str>) needs { std.sys.Stdio } fails { std.sys.IoError } {
    for name in names {
        std.sys.Stdio.write_out("hi $name\n")?
    }
}
```

```scala
// ZIO
def greetAll(names: List[String]): IO[IOException, Unit] =
  ZIO.foreachDiscard(names)(name => Console.printLine(s"hi $name"))
```

The `?` passes a failure up to the caller. It marks where the function might leave early, which `flatMap` does invisibly.

## Refactoring works differently

This prints `hi` once:

```rust
// Blood
let hi = std.sys.Stdio.write_out("hi\n")?
let _ = hi
let _ = hi
```

This prints it twice:

```scala
// ZIO
val hi = Console.printLine("hi")
for
  _      <- hi *> hi
  output <- TestConsole.output
yield assertTrue(output.mkString == "hi\nhi\n")
```

So pulling an expression out into a `let` can change what a Blood program does. You keep typed errors and dependencies, but not referential transparency for effectful code. A function with no `needs` is still easy to reason about, because it can't reach the outside world.

## Combinators take closures

ZIO can add `.retryN(2)` to any effect, because the effect hasn't run yet. In Blood you pass the work as a closure.

```rust
// Blood
/// Runs `action` up to `attempts` times and returns its first success.
pub fn retry<T, E>(attempts: u64, action: () -> Result<T, E>) -> Result<T, E> requires attempts >= 1 {
    for _ in 1..attempts {
        let result = action()
        if result.is_ok() { return result }
    }
    action()
}
```

```rust
// Blood, calling it
let answer = retry(3) {
    calls += 1
    try flaky(calls)
}?
```

```scala
// ZIO
answer <- calls.updateAndGet(_ + 1).flatMap(flaky).retryN(2)
```

`requires` is a rule the caller has to keep. Breaking it is a [trap](4-errors.md#traps-are-not-defects), not a failure.

For real retries, use Blood's `schedule` package, which has backoff, jitter and cron: `blood pkg add schedule --caps Clock`. The flag approves its use of the clock.

Two limits will surprise you:

- **A closure that captures something can't be stored or returned.** You can only pass it straight to a call. That rules out a lot of combinator style, such as building up a pipeline of functions. A stored function has the type `fn(T) -> R`, with no captures, no `needs` and no `fails`. So there's no equivalent of keeping `A => ZIO[R, E, B]` in a `Map`.
- **Generic code can't catch an error type it doesn't know.** That's why `retry` takes a closure returning `Result<T, E>`, not one that `fails E`.

Next: [Errors and traps](4-errors.md). Blood's own card: `blood guide effects`. Full code: [effects.blood](examples/effects.blood), [EffectsSpec.scala](../zio/src/test/scala/helloworld/guide/EffectsSpec.scala).
