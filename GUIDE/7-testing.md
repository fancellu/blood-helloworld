# 7. Testing

Tests are part of the language. They can sit next to the code or in a `*_tests.blood` file, and `blood test` only reruns the ones your change could affect.

| ZIO Test | Blood |
|---|---|
| `test("name") { ... }` | `test "name" { ... }` |
| `assertTrue(a == b)` | `assert a == b` |
| `TestConsole.output` | `std.sys.Stdio.Capture.stdout_text()?` |
| `TestClock.adjust(9.hours)`, for code that reads the time | `std.sys.Clock.Test.advance(std.time.seconds(9 * 3600))` |
| `TestClock.adjust(9.hours)`, for code that uses `std.tasks.sleep` | `Tasks.Deterministic`: see [Testing time](#testing-time) |
| `check(Gen.int(0, 999)) { n => ... }` | `test "name" (seed: u64, mut t: std.Tape) { ... t.pick(1000) ... }` |

A failure that reaches the end of a test with `?` fails the test, so there's no need to handle errors.

## You provide the fakes

ZIO Test gives every test a `TestClock` and a `TestConsole`. Blood gives you nothing, so each test lists what it uses. Leave one out and it doesn't compile.

- **`std.sys.Stdio.Capture`** records output.
- **`std.sys.Clock.Test`** moves when you tell it to. It also jumps ahead, without waiting, when code calls `std.sys.Clock.sleep`, as the `schedule` package does. `Clock.Fixed` always reads zero. Neither affects `std.tasks.sleep`.
- **`std.sys.MemFs`** is a file system in memory.

## Property tests

```rust
// Blood
test "all rows fit on the pages" (seed: u64, mut t: std.Tape) {
    let rows = t.pick(1000)
    assert pages(rows) * 25 >= rows
}
```

```scala
// ZIO
test("all rows fit on the pages") {
  check(Gen.int(0, 999)) { rows =>
    assertTrue(pages(rows) * 25 >= rows)
  }
}
```

By default Blood tries 8 seeds, where ZIO tries 200 samples, so ask for more with `blood test --seeds 200`. When a test fails, Blood shrinks the input and prints a `--replay` command that repeats the failure. The [`verify`](https://github.com/anomalyco/blood/tree/dev/pkg/verify) package goes further, with model checking.

## Testing time

With ZIO you fork the effect, adjust the clock and join. In Blood you just run it:

```rust
// Blood
test "race keeps the first result" {
    provide { std.tasks.Tasks.Deterministic } { assert fastest()? == 130 }
}
```

```scala
// ZIO
test("race keeps the first result") {
  for
    fiber  <- fastest.fork
    _      <- TestClock.adjust(10.millis)
    result <- fiber.join
  yield assertTrue(result == 130)
}
```

Virtual time jumps straight to the next wake-up, so nothing waits in real time.

Add `std.tasks.SimClock` if the code also reads `std.sys.Clock`, and the clock will move in step with the sleeps.

**Virtual time can switch itself off.** It only works in Blood's test VM. `blood test` decides for itself whether to use the VM or run natively, and doesn't say which. This is what we saw with 0.0.25:

| With `Tasks.Deterministic`, the test | What happens |
|---|---|
| Starts tasks, with `fork`, `all`, `race` or `with_timeout` | Virtual time |
| Sleeps, then reads the time from `SimClock` | Virtual time |
| Only sleeps, even with `SimClock` provided | Runs natively: the sleep really waits |
| Also uses something real, like `Clock.Live` | Runs natively: tasks run one after another, so the *slower* side can win a race |

**To be sure, ask for the VM:**

```sh
blood test -k "race keeps" --engine vm
```

Blood then refuses to run a test that can't use virtual time, instead of quietly running it another way. Use `-k` to pick out the tests that need it, because ordinary tests with fakes are refused too.

If a test is slower than it should be, or a race has the wrong winner, check this first.

Next: the [cheat sheet](cheat-sheet.md). Blood's own card: `blood guide testing`. Full code: [testing.blood](examples/testing.blood), [TestingSpec.scala](../zio/src/test/scala/helloworld/guide/TestingSpec.scala).
