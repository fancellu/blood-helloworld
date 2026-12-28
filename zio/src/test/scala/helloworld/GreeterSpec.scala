package helloworld

import zio.*
import zio.test.*

import java.time.ZoneOffset

object GreeterSpec extends ZIOSpecDefault:

  def spec = suite("Greeter")(
    test("salutation changes at each boundary") {
      assertTrue(
        salutation(4) == "Good night",
        salutation(5) == "Good morning",
        salutation(11) == "Good morning",
        salutation(12) == "Good afternoon",
        salutation(17) == "Good afternoon",
        salutation(18) == "Good evening"
      )
    },
    // Swap the Greeter: tests `welcome` without any clock.
    test("welcome prints whatever the Greeter says") {
      for
        _      <- welcome("Ada")
        output <- TestConsole.output
      yield assertTrue(output.mkString == "hi Ada\n")
    }.provide(Greeter.plain),
    // Keep the real Greeter and move the clock it reads.
    test("the live Greeter follows the clock") {
      for
        greeter <- ZIO.service[Greeter]
        night   <- greeter.greet("Ada")
        _       <- TestClock.adjust(9.hours)
        morning <- greeter.greet("Ada")
        _       <- TestClock.adjust(10.hours)
        evening <- greeter.greet("Ada")
      yield assertTrue(
        night == "Good night, Ada!",
        morning == "Good morning, Ada!",
        evening == "Good evening, Ada!"
      )
    }.provide(Greeter.live),
    // Midnight UTC is 19:00 the day before.
    test("the live Greeter uses the local time zone") {
      for
        greeter <- ZIO.service[Greeter]
        _       <- TestClock.setTimeZone(ZoneOffset.ofHours(-5))
        evening <- greeter.greet("Ada")
      yield assertTrue(evening == "Good evening, Ada!")
    }.provide(Greeter.live)
  ) @@ TestAspect.silent
