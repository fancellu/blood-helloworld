package helloworld.guide

import zio.test.*

def pages(rows: Int): Int = rows / 25 + (if rows % 25 > 0 then 1 else 0)

object TestingSpec extends ZIOSpecDefault:
  def spec = suite("testing")(
    test("all rows fit on the pages") {
      check(Gen.int(0, 999)) { rows =>
        assertTrue(pages(rows) * 25 >= rows)
      }
    }
  )
