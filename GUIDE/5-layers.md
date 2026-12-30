# 5. Services and layers

This is where you'll feel at home. A `service` is a trait, a `layer` is a `ZLayer`, `needs` is `R`, and `provide` is `provide`. For the basics, see the greeter in [the side-by-side page](../zio/README.md). This chapter covers what comes next.

As a reminder, here's that program with its two sets of layers. The code stays the same, and only the ends of the arrows change. The test side is what `main_ok` provides in [main.blood](../main.blood).

![Diagram: welcome needs a Greeter and Stdio, and Greeter.Live needs a Clock. In main, those are the real clock and console. In the test, they are Clock.Fixed and Stdio.Capture.](../docs/layers.png)

## A layer with state

```rust
// Blood
/// Keeps its own state. Every `provide` starts a new count.
pub layer Ids.Counter: Ids {
    let count: std.sync.Atomic<u64> = std.sync.Atomic.new(0)
    fn next() -> u64 { count.fetch_add(1, .SeqCst) + 1 }
}
```

```scala
// ZIO, inside `object Ids`
/** Keeps its own state. Every `provide` starts a new count. */
val counter: ULayer[Ids] = ZLayer:
  for count <- Ref.make(0L)
  yield new Ids:
    def next: UIO[Long] = count.incrementAndGet
```

The `let` lines run when the layer is provided, like the effect inside a `ZLayer`. A layer can also use `defer` to clean up, like `ZLayer.scoped`.

The count is an `Atomic` because a layer's methods can only read its `let` values. A plain `u64` there couldn't be changed.

**To use a service in parallel tasks, declare it `shareable`:**

```rust
// Blood
pub shareable service Ids {
    fn next() -> u64
}
```

Without that word, calling `Ids.next()` inside `par_map` doesn't compile. The standard services, such as `Clock` and `Stdio`, are all shareable. ZIO has no such rule, so it's up to you to make a service safe to share.

## Middleware

A layer that needs its own service wraps it:

```rust
// Blood
/// Middleware: wraps whichever `Ids` is already there.
pub layer Ids.Even: Ids needs { Ids } {
    fn next() -> u64 { Ids.next() * 2 }
}
```

```rust
// Blood, using it
provide { Ids.Counter, Ids.Even } {
    assert ticket("a") == "a-2"
    assert ticket("b") == "b-4"
}
```

```scala
// ZIO, inside `object Ids`
/** Middleware: wraps whichever `Ids` it is given. */
val even: URLayer[Ids, Ids] = ZLayer.fromFunction: (inner: Ids) =>
  new Ids:
    def next: UIO[Long] = inner.next.map(_ * 2)
```

```scala
// ZIO, using it
for ab <- (ticket("a") <*> ticket("b")).provideLayer(Ids.counter >>> Ids.even)
```

Both languages sort out dependencies between *different* services for you. Wrapping the *same* service is where they part. ZIO's `provide(Ids.counter, Ids.even)` stops with "Ambiguous layers", which is why the ZIO version uses `>>>`. Blood applies wrappers from left to right, so in `provide { S.Live, S.Auth, S.Log }` a call reaches `S.Log` first.

If the service has many methods, end the wrapper with `..` to pass the rest through. `FiveHoursBehind` in [greeter.blood](../greeter.blood) does this.

## What's different from ZIO 2

- **The clock and console are in `needs`.** ZIO 2 builds them in and leaves them out of `R`. In Blood, a function that reads the time says so:

  ```text
  service_wiring: this call needs `std.sys.Clock`, which the enclosing definition does not hold
  ```

- **Only `main` and tests can bring in the outside world.** A helper that wants the real file system has to list it in `needs`. It can't quietly provide it to itself.
- **`main` gets default layers for free.** If `main` says `needs { std.sys.Stdio }`, it gets the real console. That works for any service with a default layer. `std.tasks.Tasks` doesn't have one, so leave it out of `main`'s `needs` and `provide` it inside. Tests get nothing unless they `provide` it.
- **Layers aren't values.** You can't put one in a variable, return it from a function or combine two with `>>>`. You name them in `provide`, or group them under one name: `pub layer Fakes = { std.sys.Clock.Fixed, Greeter.Plain }`.

Next: [Concurrency](6-concurrency.md). Blood's own card: `blood guide effects`. Full code: [layers.blood](examples/layers.blood), [LayersSpec.scala](../zio/src/test/scala/helloworld/guide/LayersSpec.scala).
