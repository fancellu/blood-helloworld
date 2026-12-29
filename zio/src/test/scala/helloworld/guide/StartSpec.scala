package helloworld.guide

import zio.NonEmptyChunk
import zio.test.*

enum Cup:
  case Small
  case Custom(ml: Int)

  def volume: Int = this match
    case Small      => 250
    case Custom(ml) => ml

def totalVolume(cups: List[Cup]): Int =
  cups.map(_.volume).sum

/** No `Option` and no exception: there is always a first cup. */
def firstVolume(cups: NonEmptyChunk[Cup]): Int =
  cups.head.volume

object StartSpec extends ZIOSpecDefault:
  def spec = suite("start")(
    test("volumes add up") {
      assertTrue(totalVolume(List(Cup.Small, Cup.Custom(400))) == 650)
    },
    test("a NonEmptyChunk always has a first item") {
      val cups = NonEmptyChunk(Cup.Small, Cup.Custom(400))
      assertTrue(
        firstVolume(cups) == 250,
        NonEmptyChunk.fromIterableOption(List.empty[Cup]).isEmpty
      )
    }
  )
