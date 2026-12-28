# The same program in ZIO

A port of the Blood code in the [parent folder](..) to ZIO 2.1.28 and Scala 3, with the same names, the same output and the same six tests. (On Windows, `Console.printLine` ends lines with `\r\n`, where the Blood code always writes `\n`.)

```sh
cd zio
sbt test
sbt run
```

| Blood | ZIO |
|---|---|
| [greeter.blood](../greeter.blood) | [Greeter.scala](src/main/scala/helloworld/Greeter.scala), [GreeterSpec.scala](src/test/scala/helloworld/GreeterSpec.scala) |
| [main.blood](../main.blood) | [Main.scala](src/main/scala/helloworld/Main.scala), [MainSpec.scala](src/test/scala/helloworld/MainSpec.scala) |

Blood lets you keep tests in the same file as the code, as here.

## Side by side

### The service

```rust
// Blood
pub service Greeter {
    fn greet(name: str) -> str
}
```

```scala
// ZIO
trait Greeter:
  def greet(name: String): UIO[String]
```

### A layer that uses the clock

```rust
// Blood
pub layer Greeter.Live: Greeter needs { std.sys.Clock } {
    fn greet(name: str) -> str {
        "${salutation(local_hour())}, $name!"
    }
}
```

```scala
// ZIO, inside `object Greeter`
val live: ULayer[Greeter] = ZLayer.succeed:
  new Greeter:
    def greet(name: String): UIO[String] =
      localHour.map(hour => s"${salutation(hour)}, $name!")
```

### The program

```rust
// Blood
pub fn welcome(name: str) needs { Greeter, std.sys.Stdio } fails { std.sys.IoError } {
    let line = Greeter.greet(name)
    std.sys.Stdio.write_out("$line\n")?
}
```

```scala
// ZIO
def welcome(name: String): ZIO[Greeter, IOException, Unit] =
  for
    line <- ZIO.serviceWithZIO[Greeter](_.greet(name))
    _    <- Console.printLine(line)
  yield ()
```

### A test with a swapped layer

```rust
// Blood
test "welcome prints whatever the Greeter says" {
    provide { Greeter.Plain, std.sys.Stdio.Capture } {
        welcome("Ada")?
        assert std.sys.Stdio.Capture.stdout_text()? == "hi Ada\n"
    }
}
```

```scala
// ZIO
test("welcome prints whatever the Greeter says") {
  for
    _      <- welcome("Ada")
    output <- TestConsole.output
  yield assertTrue(output.mkString == "hi Ada\n")
}.provide(Greeter.plain)
```

## What the port shows

- **Clock and console are missing from ZIO's environment type (`R`).** They are built into ZIO 2, so `welcome` only needs a `Greeter`, and nothing in the type of `Greeter.live` says it reads the clock. Blood lists both in `needs`.
- **Tests get their fakes differently.** ZIO Test supplies `TestClock` and `TestConsole` to every test. In Blood you provide layers like `Clock.Test`, `Clock.Fixed` and `Stdio.Capture` yourself, and leaving one out doesn't compile.
- **Calling a function means different things.** In ZIO, `welcome("Ada")` is a value that describes the work, and nothing happens until it is run. In Blood, the call does the work.
