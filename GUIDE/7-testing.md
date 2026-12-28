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

An ordinary test checks examples you thought of: 25 rows need 1 page, 26 rows need 2. A **property test** checks a rule that should hold for *every* input, and lets the computer pick the inputs. It's good at finding the cases you didn't think of.

Say you're splitting rows into pages of 25:

```rust
// Blood
pub fn pages(rows: u64) -> u64 { rows / 25 + if rows % 25 > 0 { 1 } else { 0 } }
```

One rule is that the pages must have room for all the rows. Here it is as a property test:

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

In ZIO, a `Gen` describes the inputs. In Blood, you ask for random values as you go, and `t.pick(1000)` gives a number from 0 to 999.

### The seed and the tape

The test never mentions `seed`, so what is it for? **`blood test` uses it.** It runs the test once for each seed, and each time it starts the random numbers in `t` from that seed. The same seed always gives the same numbers, so a failure can be repeated.

You have to declare `seed: u64` before the tape, even if you don't use it. By default Blood runs seeds 0 to 7, which makes 8 tries, where ZIO makes 200. Ask for more with `blood test --seeds 200`, or run just one with `--seed 3`.

**A `Tape` is a recording of every random choice the test makes.** Think of a cassette tape: Blood records while the test runs, and can play the recording back later. It's `mut` because each `pick` adds to it.

`pick` is the simplest choice. There's also `t.bool()`, `t.int_span(-10, 10)`, `t.ascii(20)` for text and `t.vec(...)` for lists.

### Shrinking

Random inputs find bugs, but they're often messy. Suppose `pages` forgot about the last, partly full page and just returned `rows / 25`. The test fails with 535 rows. Is there something special about 535?

**Shrinking** answers that. When a property test fails, the test runner looks for a simpler input that still fails. It keeps trying smaller ones until it can't find any more, or reaches a limit. Blood printed this for the broken version, with the test's name shortened to `...`:

```text
fail cases=1 seed=0: assertion_failed: 525 < 535
original: bt1_27_..._0_535
shrink: 14/192 probes
reduced: bt1_27_..._0_1
rerun: blood test --replay 'bt1_27_..._0_1' --engine vm
```

You can see the tape in there. `0_535` means seed 0, then one pick of 535. After 14 tries it had become `0_1`, a pick of 1, and that makes the bug obvious: one row needs a page, but `1 / 25` is 0.

Blood shrinks the *tape*, not your data. It changes the recorded numbers, plays them back, and keeps the change if the test still fails. So it works whatever you build from those numbers. The `rerun` line plays back the shortest tape, so you can use it while you fix the bug.

ZIO Test shrinks too, but there each `Gen` knows how to make its own values simpler. For the same mistake, it said:

```text
Test failed after 1 iteration with input: 1
Original input before shrinking was: 28
```

### Writing your own generator

Blood has no `Gen` type. **A generator is just a function that takes a tape and returns a value.** For text there's `t.ascii(20)` and `t.utf8(20)`, but you'll often want something more specific:

```rust
// Blood
const LETTERS: str = "abcdefghijklmnopqrstuvwxyz"

pub fn letter(mut t: std.Tape) -> str {
    let i = t.pick(LETTERS.len())
    LETTERS[i..i + 1].clone()
}

/// A lowercase word of 1 to `max` letters.
pub fn word(mut t: std.Tape, max: u64) -> str {
    let first = letter(mut t)
    let rest = t.vec(max - 1) { mut t => letter(mut t) }
    let others = std.text.join(rest, "")
    "$first$others"
}
```

```scala
// ZIO
/** A lowercase word of 1 to `max` letters. */
def word(max: Int): Gen[Any, String] =
  Gen.stringBounded(1, max)(Gen.char('a', 'z'))
```

To build bigger generators, ZIO combines `Gen`s with `for`. Blood just calls the functions. If you put that code in a `std.Draw` for your type, `t.draw()` can use it, and so can any type that derives `std.Draw`:

```rust
// Blood
impl std.Draw for Email {
    fn draw(mut tape: std.Tape) -> Email {
        let name = word(mut tape, 8)
        let site = word(mut tape, 8)
        Email { text: "$name@$site.com" }
    }
}

@derive(std.Draw, Show)
pub struct User { email: Email, age: u8 }
```

```scala
// ZIO
val email: Gen[Any, Email] =
  for
    name <- word(8)
    site <- word(8)
  yield Email(s"$name@$site.com")
```

In the test, the type tells Blood what to generate:

```rust
// Blood
test "every user has a proper email" (seed: u64, mut t: std.Tape) {
    let user: User = t.draw()
    let parts = user.email.text.split("@")
    assert parts.len() == 2 && !parts[0].is_empty()
}
```

**Two tips for good shrinking:**

- **Use `t.vec` for lists and text, not your own loop.** It marks where each item starts, so Blood can remove whole items. We tried a test that fails on any word containing a `q`. This `word` shrank to `aq`. A version with its own loop got stuck at 16 letters.
- **Put the simplest choice first.** Shrinking heads towards 0, which is why `LETTERS` starts with `a`.

To skip an input you don't want, call `t.reject()` and then `return`. Generating only good inputs is better, though, because each skipped one is a wasted try.

### Finding a rule to test

The hard part is thinking of a rule that isn't just the same code again. These usually work:

- **There and back:** decoding what you encoded gives you the original.
- **Something that never changes:** sorting a list keeps the same number of items.
- **A slow but simple version:** your clever code gives the same answer as the obvious code.

Random inputs can still miss a bug. For small state machines, Blood's [`verify`](https://github.com/anomalyco/blood/tree/dev/pkg/verify) package can do **model checking**, which tries every state the design can reach instead of a random few.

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
