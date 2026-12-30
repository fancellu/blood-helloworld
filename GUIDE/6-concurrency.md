# 6. Concurrency

The operations will be familiar. They're built into the language, and all of them are structured: a task can't outlive the block that started it.

```rust
// Blood
pub fn total() -> u64 needs { std.tasks.Tasks } fails { std.tasks.Cancelled } {
    let (tea, milk) = all { price("tea", 20, 250)?, price("milk", 10, 120)? }
    tea + milk
}

pub fn fastest() -> u64 needs { std.tasks.Tasks } fails { std.tasks.Cancelled } {
    race { price("slow", 40, 100)?, price("fast", 10, 130)? }
}

pub fn within(limit_ms: i64) -> u64 needs { std.tasks.Tasks } fails { std.tasks.Cancelled, std.tasks.Timeout } {
    with_timeout(std.time.millis(limit_ms)) { price("slow", 40, 100)? }
}
```

```scala
// ZIO
def total: UIO[Int] =
  price(20.millis, 250).zipWithPar(price(10.millis, 120))(_ + _)

def fastest: UIO[Int] =
  price(40.millis, 100).race(price(10.millis, 130))

def within(limit: Duration): IO[Timeout.type, Int] =
  price(40.millis, 100).timeoutFail(Timeout)(limit)
```

| ZIO | Blood |
|---|---|
| `a.zipPar(b)` | `all { a()?, b()? }` |
| `a.raceFirst(b)`: first to finish, even if it fails | `race { a()?, b()? }` |
| `a.race(b)`: first to succeed | `race_ok { a()?, b()? }` |
| `a.timeoutFail(e)(d)` | `with_timeout(d) { a()? }`, which fails with `Timeout` |
| `a.fork`, `fiber.join` | `let t = fork { a()? }`, then `t.join()?`, inside `scope { ... }`. Use `t.join_ok()` if the task can't fail. A forked task can have only [one error type](4-errors.md#a-list-of-errors-isnt-a-type). |
| `ZIO.foreachPar(xs)(f)` | `std.tasks.par_map(xs) { x => f(x) }`, if `f` can't fail. If it can, use `std.tasks.all_n`, whose closure returns a `Result`. Services used inside must be [`shareable`](5-layers.md#a-layer-with-state). |
| `Ref`, `Queue` | `std.sync.Atomic` or `Mutex`, `std.sync.Channel` |

**Mind the names:** Blood's `race` is ZIO's `raceFirst`. In the example above it makes no difference, because neither side fails.

## Concurrency is a service

Code that runs tasks says `needs { std.tasks.Tasks }`. You choose the scheduler where you provide it:

- **`std.tasks.PoolTasks`** runs tasks on operating system threads. Use it in `main`.
- **`std.tasks.Tasks.Deterministic`** runs them one at a time in virtual time. Use it in [tests](7-testing.md).

Tasks aren't fibers. In ZIO, a hundred thousand sleeping fibers are fine. With `PoolTasks`, `sleep` and other waits can block a thread, so limit how much you start at once with `scope(max_concurrency = N)`.

## Cancelling is cooperative

ZIO can interrupt a fiber between any two steps. Blood only *asks* a task to stop, and the task notices at certain points:

- **These wake up:** `std.tasks.sleep`, sending and receiving on a channel, and most network waits.
- **These don't:** a loop that's busy computing, `std.sys.Clock.sleep`, `Semaphore.acquire` and `Latch.wait`. In a long loop, check `std.tasks.scope_cancelled()` yourself. For `Semaphore` and `Latch`, use their `_timeout` versions.

**There are two sleeps.** Inside a task, use `std.tasks.sleep`. `std.sys.Clock.sleep` ignores cancelling: when we put a 300 ms one inside a 20 ms `with_timeout`, it ran to the end. The `schedule` package waits on `std.sys.Clock` too, so a retry in the middle of its backoff can't be cut short.

![Timeline: a 20 ms timeout around a 300 ms sleep. ZIO.sleep and std.tasks.sleep stop at 20 ms. std.sys.Clock.sleep runs for the full 300 ms, and only then does with_timeout return.](../docs/timeout.png)

**Cleanup is protected, but not in the test VM.** ZIO finalizers can't be interrupted. Since 0.0.27, the same goes for a `defer` in a cancelled Blood task: `std.tasks.sleep` and channel operations in it wait as long as they need to. In [virtual time](7-testing.md#testing-time) they still give up at once, so a test can miss cleanup that works in the real program.

You can see this in the types. `sleep` fails with `Cancelled`, which is why `total` lists it. In ZIO, interruption never shows up in `E`.

`race` and `with_timeout` wait for the cancelled task to finish. If it never notices, they never return.

Next: [Testing](7-testing.md). Blood's own card: `blood guide concurrency`. Full code: [concurrency.blood](examples/concurrency.blood), [ConcurrencySpec.scala](../zio/src/test/scala/helloworld/guide/ConcurrencySpec.scala).
