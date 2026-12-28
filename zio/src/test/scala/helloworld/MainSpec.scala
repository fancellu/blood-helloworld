package helloworld

import zio.*
import zio.test.*

object MainSpec extends ZIOSpecDefault:

  def spec = suite("Main")(
    test("greets") {
      assertTrue(greet == "hello from hello\n")
    },
    test("main_ok") {
      for
        _      <- Main.run
        output <- TestConsole.output
      yield assertTrue(output.mkString == "hello from hello\nclock: 0\nGood night, Scala dev!\n")
    }
  ) @@ TestAspect.silent
