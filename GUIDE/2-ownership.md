# 2. Ownership

This is the part ZIO doesn't prepare you for. Blood has no garbage collector. Every value has one owner, and the compiler decides when it's freed. If you know Rust, this is the same idea without lifetime annotations.

## Three ways to pass a value

```rust
// Blood
/// Reads: borrows the basket.
pub fn count(basket: Basket) -> u64 { basket.items.len() }

/// Changes it: the caller has to write `mut`.
pub fn add(mut basket: Basket, item: str) { basket.items.push(item.clone()) }

/// Takes it: the caller can't use it afterwards.
pub fn checkout(move basket: Basket) -> Vec<str> {
    let Basket { items } = move basket
    items
}
```

For arguments, you have to write `mut` in the call, so you can see at a glance what might change:

```rust
// Blood
let basket = Basket { items: [] }
add(mut basket, "tea")
add(mut basket, "milk")
assert count(basket) == 2
let items = checkout(move basket)
```

Write `move` too, as a habit. Blood usually lets you leave it out, but `checkout(basket)` still takes the basket away from you, and the call no longer shows it.

**Method calls are the main exception.** The value before the dot can change without a `mut`. `v.push(1)` and `v.sort()` both change `v`, and so can methods you write yourself. To know for sure, look at the method's signature. Its first parameter is the value before the dot, and `mut` there means the method can change it.

The other exception is types made for sharing, such as `Atomic` and `Mutex`. Like a `Ref`, they can change through an ordinary argument.

In the example above, using `basket` after the last line doesn't compile:

```text
use_after_move: use of moved value `basket` (moved at expr 17)
```

Why does `add` call `item.clone()`? It only borrowed `item`, and the basket needs to own what it stores. Copies are always written out, so you can see what they cost.

Some reads copy too. `v.get(i)`, `map.get(k)` and `v.filter(...)` clone what they return. To look without copying, use `v[i]` or `get_view`.

## One writer or many readers

This rule causes most of the compile errors you'll see at first: while something is looking at a value, nothing can change it. And in Blood, `let first = items[0]` doesn't copy the item, it only looks at it.

```rust
// Blood
let items: Vec<str> = ["tea"]
let first = items[0].clone()
items.push("milk")
assert first == "tea" && items.len() == 2
```

Take out the `.clone()` and it doesn't compile, because `first` is still looking at `items` when `push` changes it:

```text
live_view: cannot mutate or move `items` while view `first` borrows it
```

Often you don't need the clone. Finish with `first` before you change `items`, and the problem goes away.

**What about `let b = a`?** It never makes a second list. What it does depends on how you use `b`:

```rust
// Blood
let a: Vec<u64> = [1, 2]
let b = a
assert a.len() == 2 && b.len() == 2

let c: Vec<u64> = [1, 2]
let d = c
d.push(3)
assert d.len() == 3
```

If you only read `b`, it's a view, and you can keep using `a` too. If you change `d`, it takes the list over. Using `c` after that is a `use_after_move` error. For two separate lists, write `a.clone()`.

- **`.clone()` copies everything.** Scala's `List` and `Map` share their structure, so keeping an old version is cheap. Cloning a `Vec` or `Map` in Blood copies every element.
- **`@derive(Copy)` types copy themselves.** Numbers and small structs of plain data can use it. Anything holding a `str` or a `Vec` can't.

## Cleaning up: `defer` instead of `acquireRelease`

```rust
// Blood
/// `defer` runs on every way out of the block it's in, last one first.
pub fn use_connection(broken: bool) needs { std.sys.Stdio } fails { std.sys.IoError, std.NotFound } {
    say("open")?
    defer say_quiet("close")
    if broken { fail std.NotFound {} }
    say("use")?
}
```

```scala
// ZIO
def useConnection(broken: Boolean): IO[IOException | NotFound.type, Unit] =
  ZIO.scoped:
    for
      _ <- ZIO.acquireRelease(Console.printLine("open"))(_ => Console.printLine("close").ignore)
      _ <- ZIO.fail(NotFound).when(broken)
      _ <- Console.printLine("use")
    yield ()
```

Both print `open`, `close` when it fails, and `open`, `use`, `close` when it doesn't. There's also `errdefer`, which runs only on failure.

A `defer` belongs to its block, not to the function. Inside an `if` or a loop body, it runs when that `if` or that turn of the loop ends.

**One big difference:** `defer` doesn't run when the program [traps](4-errors.md#traps-are-not-defects). ZIO runs finalizers even after a defect.

## Linear types: a `Scope` you can't forget

In ZIO, nothing stops you opening a file and never closing it, unless its API makes you use `Scope`. In Blood, a type can be `linear`, which means it must be used up exactly once. File handles are linear.

```rust
// Blood
/// `Fd` is linear: leaving out the close doesn't compile.
pub fn save(path: str, text: str) needs { std.sys.Fs } fails { std.sys.IoError } {
    let file = std.sys.Fs.open(path, std.sys.OpenHow.Truncate)?
    defer std.sys.Fs.close_quiet(move file)
    std.sys.Fs.write_all(file, text)?
}
```

Leave out the `defer` line and you get:

```text
linear_not_consumed: linear value `file` must be consumed before scope exit
hint: consume `file` on every exit path (e.g. `close(move file)` or return it)
```

Tasks are linear too, so you can't fork one and forget it. So are `Mutex`, `Channel` and `Shared`: each has to be finished with, for example with `Mutex.into_inner` or `Channel.release`. `Atomic` isn't linear, so it's the easiest replacement for a simple `Ref`.

Next: [Effects](3-effects.md). Blood's own card: `blood guide ownership`. Full code: [ownership.blood](examples/ownership.blood), [ResourcesSpec.scala](../zio/src/test/scala/helloworld/guide/ResourcesSpec.scala).
