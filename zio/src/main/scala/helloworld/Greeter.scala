package helloworld

import zio.*

import java.io.IOException

/** The interface. */
trait Greeter:
  def greet(name: String): UIO[String]

object Greeter:

  /** Greets by the local time of day.
    *
    * It uses the clock, but the type doesn't say so: `Clock` is built into ZIO 2.
    */
  val live: ULayer[Greeter] = ZLayer.succeed:
    new Greeter:
      def greet(name: String): UIO[String] =
        localHour.map(hour => s"${salutation(hour)}, $name!")

  /** Always says the same thing, for testing code that uses a Greeter. */
  val plain: ULayer[Greeter] = ZLayer.succeed:
    new Greeter:
      def greet(name: String): UIO[String] = ZIO.succeed(s"hi $name")

/** The program. It asks for a Greeter and doesn't know which one it gets. */
def welcome(name: String): ZIO[Greeter, IOException, Unit] =
  for
    line <- ZIO.serviceWithZIO[Greeter](_.greet(name))
    _    <- Console.printLine(line)
  yield ()

/** Pure, so it needs no effect type. */
private[helloworld] def salutation(hour: Int): String =
  if hour < 5 then "Good night"
  else if hour < 12 then "Good morning"
  else if hour < 18 then "Good afternoon"
  else "Good evening"

/** The local hour, 0 to 23. */
private def localHour: UIO[Int] =
  Clock.localDateTime.map(_.getHour)
