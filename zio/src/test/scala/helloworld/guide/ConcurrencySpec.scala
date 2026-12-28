package helloworld.guide

import zio.*
import zio.test.*

case object Timeout

def price(delay: Duration, pence: Int): UIO[Int] =
  ZIO.sleep(delay).as(pence)

def total: UIO[Int] =
  price(20.millis, 250).zipWithPar(price(10.millis, 120))(_ + _)

def fastest: UIO[Int] =
  price(40.millis, 100).race(price(10.millis, 130))

def within(limit: Duration): IO[Timeout.type, Int] =
  price(40.millis, 100).timeoutFail(Timeout)(limit)

object ConcurrencySpec extends ZIOSpecDefault:
  def spec = suite("concurrency")(
    test("zipWithPar keeps both results") {
      for
        fiber  <- total.fork
        _      <- TestClock.adjust(20.millis)
        result <- fiber.join
      yield assertTrue(result == 370)
    },
    test("race keeps the first result") {
      for
        fiber  <- fastest.fork
        _      <- TestClock.adjust(10.millis)
        result <- fiber.join
      yield assertTrue(result == 130)
    },
    test("timeoutFail fails when time runs out") {
      for
        fiber  <- within(10.millis).either.fork
        _      <- TestClock.adjust(10.millis)
        result <- fiber.join
      yield assertTrue(result == Left(Timeout))
    },
    test("foreachPar keeps the order") {
      for result <- ZIO.foreachPar(List(1, 2, 3))(n => ZIO.succeed(n * 10))
      yield assertTrue(result == List(10, 20, 30))
    }
  )
