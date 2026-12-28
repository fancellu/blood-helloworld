# 8. Advanced testing

The tests in [chapter 7](7-testing.md) check examples that you thought of. This chapter is about finding the bugs you didn't think of:

- **[Property tests](#property-tests)** check a rule against lots of random inputs. If you've used `check` and `Gen` in ZIO Test, you know the idea.
- **[Model checking](#model-checking)** checks a rule against every state a small design can get into. This will probably be new.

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

Random inputs can still miss a bug. For a small design, [model checking](#model-checking) tries everything instead.

## Model checking

A property test tries *some* inputs. A **model checker** tries *every* state a design can get into, and either finds a way to break your rule or shows that there isn't one. ZIO Test doesn't include one.

It's at its best with concurrency bugs, because they depend on who goes first. You'll know this one:

```scala
// ZIO
/** Two steps, so another fiber can get in between them. */
def addOne(count: Ref[Int]): UIO[Unit] =
  count.get.flatMap(n => count.set(n + 1))
```

If two fibers run it at the same time, the count can end up as 1 instead of 2. An ordinary test might pass a thousand times before it catches that.

### Describing the design

You don't check your real code. You write a **model**: a small, simplified version of the design. Here, two tasks each add 1 to a count, and each task has either not started, has read the count, or is done:

```rust
// Blood
pub enum Progress { Start, HasRead { seen: u64 }, Done }

@derive(Copy, Eq, Ord, Hash)
pub struct State { count: u64, a: Progress, b: Progress }
```

This function moves one task forward by one step. With `atomic`, it adds 1 all at once, like `Ref.update`. Without it, it reads first and writes later, like `addOne`:

```rust
// Blood
priv fn advance(count: u64, task: Progress, atomic: bool) -> Option<(u64, Progress)> {
    match task {
        .Start => if atomic { .Some((count + 1, .Done)) } else { .Some((count, .HasRead { seen: count })) },
        .HasRead { seen } => .Some((seen + 1, .Done)),
        .Done => .None,
    }
}
```

The `verify` package then needs four things from you: where it starts (`init`), who could move next (`actions`), what happens when they do (`step`), and the rule (`check`). The rule is the interesting one:

```rust
// Blood
fn check(_m: Self, s: State, mut broken: Vec<verify.FailureId>) {
    if s.a == .Done && s.b == .Done && s.count != 2 {
        broken.push(verify.FailureId.invariant("add twice", .Custom("lost update")))
    }
}
```

The rest is in [modelling.blood](examples/modelling.blood). To use `verify` in your own project, run `blood pkg add verify`.

### What it finds

```rust
// Blood
test "adding in one step never loses an update" {
    let model = verify.spec<AddTwice, State, Turn>(AddTwice { atomic: true })
    assert model.try_explore(.{ name: "one step" }).verdict is .Proved { .. }
}

test "reading and then writing can lose one" {
    let model = verify.spec<AddTwice, State, Turn>(AddTwice { atomic: false })
    let verdict = model.try_explore(.{ name: "two steps" }).verdict
    assert verdict is .Violated { witness: .Trace { steps, .. }, .. } && steps == [.A, .B, .A, .B]
}
```

`Proved` means it visited every state and the rule always held. `Violated` comes with the steps that break it:

| Step | What happens | Count |
|---|---|---|
| A | A reads 0 | 0 |
| B | B reads 0 | 0 |
| A | A writes 1 | 1 |
| B | B writes 1, and A's update is lost | 1 |

It finds this every time, with no luck involved.

### What it can't do

- **It proves the model, not your program.** If the model leaves something out, the proof does too. `verify` can also replay the model's steps against your real code, with `conform`.
- **It only suits small designs.** Every extra task or value multiplies the number of states. If you set a limit and it's reached, you get `Bounded`, which isn't a proof.

It's worth the effort for things like locks, retries, caches and message protocols, where the design is small but the order of events is hard to think through.

Next: the [cheat sheet](cheat-sheet.md). Blood's own card: `blood guide testing`. Full code: [testing.blood](examples/testing.blood), [modelling.blood](examples/modelling.blood), [TestingSpec.scala](../zio/src/test/scala/helloworld/guide/TestingSpec.scala).
