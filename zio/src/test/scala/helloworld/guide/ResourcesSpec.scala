package helloworld.guide

import zio.*
import zio.test.*

import java.io.IOException

case object NotFound

def useConnection(broken: Boolean): IO[IOException | NotFound.type, Unit] =
  ZIO.scoped:
    for
      _ <- ZIO.acquireRelease(Console.printLine("open"))(_ => Console.printLine("close").ignore)
      _ <- ZIO.fail(NotFound).when(broken)
      _ <- Console.printLine("use")
    yield ()

object ResourcesSpec extends ZIOSpecDefault:
  def spec = suite("resources")(
    test("release runs on success") {
      for
        _      <- useConnection(broken = false)
        output <- TestConsole.output
      yield assertTrue(output.mkString == "open\nuse\nclose\n")
    },
    test("release runs on failure") {
      for
        _      <- useConnection(broken = true).ignore
        output <- TestConsole.output
      yield assertTrue(output.mkString == "open\nclose\n")
    }
  ) @@ TestAspect.silent
