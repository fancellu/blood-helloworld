package helloworld.guide

import zio.test.*

def pages(rows: Int): Int = rows / 25 + (if rows % 25 > 0 then 1 else 0)

/** A lowercase word of 1 to `max` letters. */
def word(max: Int): Gen[Any, String] =
  Gen.stringBounded(1, max)(Gen.char('a', 'z'))

case class Email(text: String)

val email: Gen[Any, Email] =
  for
    name <- word(8)
    site <- word(8)
  yield Email(s"$name@$site.com")

case class User(email: Email, age: Int)

val user: Gen[Any, User] =
  email.zipWith(Gen.int(0, 255))(User(_, _))

object TestingSpec extends ZIOSpecDefault:
  def spec = suite("testing")(
    test("all rows fit on the pages") {
      check(Gen.int(0, 999)) { rows =>
        assertTrue(pages(rows) * 25 >= rows)
      }
    },
    test("a word has 1 to 8 letters") {
      check(word(8)) { text =>
        assertTrue(text.length >= 1, text.length <= 8)
      }
    },
    test("every user has a proper email") {
      check(user) { user =>
        val parts = user.email.text.split("@")
        assertTrue(parts.length == 2, parts(0).nonEmpty)
      }
    }
  )
