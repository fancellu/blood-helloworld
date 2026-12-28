package helloworld.guide

import scala.compiletime.constValueTuple
import scala.deriving.Mirror

import zio.test.*

trait Diff[A]:
  /** The names of the fields that differ. */
  def changed(old: A, next: A): List[String]

object Diff:
  inline def derived[A <: Product](using m: Mirror.ProductOf[A]): Diff[A] =
    val names = constValueTuple[m.MirroredElemLabels].toList.map(_.toString)
    (old, next) =>
      names.zip(old.productIterator.zip(next.productIterator)).collect:
        case (name, (before, after)) if before != after => name

case class Profile(name: String, email: String, age: Int) derives Diff

object DerivingSpec extends ZIOSpecDefault:
  def spec = suite("deriving")(
    test("changed names the fields that differ") {
      val old  = Profile("Ada", "ada@old.com", 36)
      val next = Profile("Ada", "ada@new.com", 37)
      val diff = summon[Diff[Profile]]
      assertTrue(diff.changed(old, next) == List("email", "age"), diff.changed(old, old).isEmpty)
    }
  )
