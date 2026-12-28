package helloworld.guide

import zio.*
import zio.test.*

trait Ids:
  def next: UIO[Long]

object Ids:
  /** Keeps its own state. Every `provide` starts a new count. */
  val counter: ULayer[Ids] = ZLayer:
    for count <- Ref.make(0L)
    yield new Ids:
      def next: UIO[Long] = count.incrementAndGet

  /** Middleware: wraps whichever `Ids` it is given. */
  val even: URLayer[Ids, Ids] = ZLayer.fromFunction: (inner: Ids) =>
    new Ids:
      def next: UIO[Long] = inner.next.map(_ * 2)

def ticket(name: String): URIO[Ids, String] =
  ZIO.serviceWithZIO[Ids](_.next).map(id => s"$name-$id")

object LayersSpec extends ZIOSpecDefault:
  def spec = suite("layers")(
    test("a layer can hold state") {
      for
        ab <- (ticket("a") <*> ticket("b")).provide(Ids.counter)
        c  <- ticket("c").provide(Ids.counter)
      yield assertTrue(ab == ("a-1", "b-2"), c == "c-1")
    },
    test("a layer can wrap another") {
      for ab <- (ticket("a") <*> ticket("b")).provideLayer(Ids.counter >>> Ids.even)
      yield assertTrue(ab == ("a-2", "b-4"))
    }
  )
