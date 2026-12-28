package helloworld.guide

import zio.*
import zio.test.*

import java.io.IOException

case class Flaky(attempt: Int)

def flaky(attempt: Int): IO[Flaky, String] =
  if attempt < 3 then ZIO.fail(Flaky(attempt)) else ZIO.succeed("done")

def greetAll(names: List[String]): IO[IOException, Unit] =
  ZIO.foreachDiscard(names)(name => Console.printLine(s"hi $name"))

object EffectsSpec extends ZIOSpecDefault:
  def spec = suite("effects")(
    test("a val holds the effect, not the result") {
      val hi = Console.printLine("hi")
      for
        _      <- hi *> hi
        output <- TestConsole.output
      yield assertTrue(output.mkString == "hi\nhi\n")
    },
    test("ZIO.foreach") {
      for
        _      <- greetAll(List("Ada", "Alan"))
        output <- TestConsole.output
      yield assertTrue(output.mkString == "hi Ada\nhi Alan\n")
    },
    test("retry is a method on the effect") {
      for
        calls  <- Ref.make(0)
        answer <- calls.updateAndGet(_ + 1).flatMap(flaky).retryN(2)
        count  <- calls.get
      yield assertTrue(answer == "done", count == 3)
    }
  ) @@ TestAspect.silent
