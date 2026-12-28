# 4. Errors and traps

`fails { ... }` is the `E` channel. It lists every type of failure, like a Scala 3 union.

```rust
// Blood
/// Two kinds of failure, so the row lists both.
pub fn start(settings: Map<str, str>) -> str fails { ConfigError, Refused } {
    connect(read_port(settings)?)?
}

/// Handles everything, so there is no `fails`.
pub fn describe(settings: Map<str, str>) -> str {
    try {
        start(settings)?
    } catch {
        ConfigError.Missing { key } => "set $key first",
        ConfigError.BadPort { value } => "$value is not a port",
        Refused { port } => "port $port is reserved",
    }
}
```

```scala
// ZIO
/** Two kinds of failure, so the type lists both. */
def start(settings: Map[String, String]): IO[ConfigError | Refused, String] =
  readPort(settings).flatMap(connect)

/** Handles everything, so the error type is `Nothing`. */
def describe(settings: Map[String, String]): UIO[String] =
  start(settings).catchAll:
    case ConfigError.Missing(key)   => ZIO.succeed(s"set $key first")
    case ConfigError.BadPort(value) => ZIO.succeed(s"$value is not a port")
    case Refused(port)              => ZIO.succeed(s"port $port is reserved")
```

Despite the keywords, this isn't Java-style `try`/`catch`. Nothing is thrown behind your back. A `catch` that misses a case doesn't compile:

```text
non_exhaustive_match: this `catch` does not cover every case of `x.Down`
```

## The everyday operations

| ZIO | Blood |
|---|---|
| `ZIO.fail(Refused(port))` | `fail Refused { port }` |
| Letting `for` pass an error on | `f()?` |
| `f.orElseSucceed(8080)` | `f() ?? 8080` |
| `f.either` | `try f()`, which gives a `Result` |
| `f.catchAll { ... }` | `try { f()? } catch { ... }` |
| `f.catchSome { ... }` | The same, ending with `_ => ?` to pass the rest on |

## Things to watch for

- **`fail` stops the function.** You don't need to return anything after it.
- **Errors are structs or enums.** `fails { str }` isn't allowed.
- **`try f()` gives a `Result` only if there's exactly one error type.** With two or more, use `catch`, or accept an `Option` and lose the error.
- **`e => ...` can only print `e` when one error type is left.** If several are left, all you can do with `e` is fail with it again. Give each type its own arm.

## Traps are not defects

Overflow, a bad index and a broken `requires` are **traps**. They look like ZIO defects, but they're much harsher:

![Flowchart: a failure stops the function, runs defer and can be caught, so the program carries on. A trap skips defer, can't be caught, and ends the whole program.](diagrams/failure-or-trap.svg)

| | ZIO defect | Blood trap |
|---|---|---|
| Can the program catch it? | Yes: `catchAllDefect`, `Cause` | No |
| Do finalizers run? | Yes | No, `defer` is skipped |
| What ends? | The fiber | The whole program |

There's no `Cause` in Blood, and no `orDie` that something higher up can recover from. If a caller might want to handle it, put it in `fails`. For example, `v[i]` traps on a bad index, while `v.get(i)?` fails with `NotFound`.

Next: [Services and layers](5-layers.md). Blood's own cards: `blood guide effects`, `blood guide traps`. Full code: [errors.blood](examples/errors.blood), [ErrorsSpec.scala](../zio/src/test/scala/helloworld/guide/ErrorsSpec.scala).
