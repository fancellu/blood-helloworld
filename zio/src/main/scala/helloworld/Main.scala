package helloworld

import zio.*

import java.io.IOException

private[helloworld] def greet: String = "hello from hello\n"

object Main extends ZIOAppDefault:

  def run: IO[IOException, Unit] =
    for
      ts <- Clock.nanoTime
      _  <- Console.print(greet)
      _  <- Console.printLine(s"clock: $ts")
      _  <- welcome("Scala dev").provide(Greeter.live)
    yield ()
