# 1. Reading Blood

Most of Blood reads like Scala 3 with braces. Here's an enum, a method and a loop.

```rust
// Blood
@derive(Copy, Eq, Show)
pub enum Cup {
    Small
    Custom { ml: u64 }
}

/// The first parameter is a `Cup`, so this is a method: `cup.volume()`.
pub fn Cup.volume(cup: Cup) -> u64 {
    match cup {
        .Small => 250,
        .Custom { ml } => ml,
    }
}

pub fn total_volume(cups: Vec<Cup>) -> u64 {
    let total: u64 = 0
    for cup in cups {
        total += cup.volume()
    }
    total
}
```

```scala
// Scala 3
enum Cup:
  case Small
  case Custom(ml: Int)

  def volume: Int = this match
    case Small      => 250
    case Custom(ml) => ml

def totalVolume(cups: List[Cup]): Int =
  cups.map(_.volume).sum
```

## What looks different

| Scala | Blood | Notes |
|---|---|---|
| `import zio.*` | nothing | There are no imports. Write the full path, like `std.sys.Clock.now()`. Common names such as `Vec`, `Map` and `Option` work bare. |
| `val x = 1` | `let x: u64 = 1` | `let` can be reassigned, like `var`. There is no `val`. |
| `Some(x)`, `None` | `.Some(x)`, `.None` | The leading dot means "a case of the expected type". |
| `s"hi $name"` | `"hi $name"` | Every string interpolates. Use `${...}` for anything longer than a name. |
| `xs.filter(x => x > 3)` | `xs.filter { x => x > 3 }` | |
| `for x <- xs if x > 2 yield x * 10` | `[x * 10 for x in xs if x > 2]` | Only one `for` is allowed, so use nested loops where Scala has several generators. It builds a list, and has nothing to do with effects. |
| `xs.map(_ + 1)` | `xs.map { x => x + 1 }` | There's no `_` shorthand for lambdas. `_` still works for things you ignore: `_ => 0` in a `match`, `.Some(_)`, `for _ in 0..3`. |
| `opt match { case Some(v) => ... }` | `if opt is .Some(v) { ... }` | For a single case. `match` works too, and must be exhaustive. |
| `x.toLong` | `x.to_i64()` | |
| `derives Eq` | `@derive(Eq)` | `Copy` in the example above means the value is copied freely, like an `Int`. See [chapter 2](2-ownership.md#one-writer-or-many-readers). You can also [write your own](9-deriving.md). |
| `List`, `Map` | `Vec`, `Map` | Both are mutable in Blood. |
| `NonEmptyChunk` | `std.NonEmptyVec` | A list that can't be empty, so `first` always works. |

As in Scala, `if` and `match` are expressions, and a function returns its last expression.

## Three habits to drop

- **Assuming immutability.** `let`, `Vec` and `Map` are all mutable. Blood controls change through [ownership](2-ownership.md) instead: a function can't modify an argument unless you write `mut` in the call. The exception is the value before the dot: `names.sort()` changes `names` without a `mut` in the call.
- **Reaching for `fold` or recursion.** A loop with a local variable is normal here. Blood doesn't guarantee tail calls, so deep recursion can overflow the stack.
- **Trusting a conversion.** `to_u64()` on a negative integer wraps instead of failing. Ordinary `+`, `-` and `*` do the opposite: they stop the program on overflow, where Scala's `Int` silently wraps.

Next: [Ownership](2-ownership.md). Blood's own card: `blood guide language`.
