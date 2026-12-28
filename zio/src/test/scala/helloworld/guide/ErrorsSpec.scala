package helloworld.guide

import zio.*
import zio.test.*

enum ConfigError:
  case Missing(key: String)
  case BadPort(value: String)

case class Refused(port: Long)

def readPort(settings: Map[String, String]): IO[ConfigError, Long] =
  for
    text <- ZIO.fromOption(settings.get("port")).orElseFail(ConfigError.Missing("port"))
    port <- ZIO.fromOption(text.toLongOption.filter(_ >= 0)).orElseFail(ConfigError.BadPort(text))
  yield port

def connect(port: Long): IO[Refused, String] =
  if port < 1024 then ZIO.fail(Refused(port)) else ZIO.succeed(s"connected to $port")

/** Two kinds of failure, so the type lists both. */
def start(settings: Map[String, String]): IO[ConfigError | Refused, String] =
  readPort(settings).flatMap(connect)

/** Handles everything, so the error type is `Nothing`. */
def describe(settings: Map[String, String]): UIO[String] =
  start(settings).catchAll:
    case ConfigError.Missing(key)   => ZIO.succeed(s"set $key first")
    case ConfigError.BadPort(value) => ZIO.succeed(s"$value is not a port")
    case Refused(port)              => ZIO.succeed(s"port $port is reserved")

object ErrorsSpec extends ZIOSpecDefault:
  def spec = suite("errors")(
    test("each failure is handled") {
      for
        missing  <- describe(Map.empty)
        bad      <- describe(Map("port" -> "http"))
        reserved <- describe(Map("port" -> "80"))
        ok       <- describe(Map("port" -> "8080"))
      yield assertTrue(
        missing == "set port first",
        bad == "http is not a port",
        reserved == "port 80 is reserved",
        ok == "connected to 8080"
      )
    },
    test("orElseSucceed gives a default") {
      for port <- readPort(Map.empty).orElseSucceed(8080L)
      yield assertTrue(port == 8080L)
    },
    test("either gives an Either") {
      for result <- connect(80).either
      yield assertTrue(result == Left(Refused(80)))
    }
  )
