package helloworld.guide

import zio.test.*

enum Cup:
  case Small
  case Custom(ml: Int)

  def volume: Int = this match
    case Small      => 250
    case Custom(ml) => ml

def totalVolume(cups: List[Cup]): Int =
  cups.map(_.volume).sum

object StartSpec extends ZIOSpecDefault:
  def spec = suite("start")(
    test("volumes add up") {
      assertTrue(totalVolume(List(Cup.Small, Cup.Custom(400))) == 650)
    }
  )
