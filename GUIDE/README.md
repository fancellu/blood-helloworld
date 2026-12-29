<p align="center">
  <img src="../docs/guide.png" width="100%" alt="Blood for ZIO developers: you already know ZIO 2 and Scala 3, so start from there. Below it, a line of Blood: pub fn start(settings: Map&lt;str, str&gt;) -&gt; str fails { ConfigError, Refused }">
</p>

<p align="center">
  <a href="../README.md">README</a> ·
  <a href="1-reading-blood.md"><b>Start reading</b></a> ·
  <a href="cheat-sheet.md">Cheat sheet</a> ·
  <a href="../BLOOD_VS_ZIO.md">Blood vs ZIO</a> ·
  <a href="#the-code-is-real">The code</a>
</p>

A short guide to [Blood](https://github.com/anomalyco/blood) for people who already know ZIO 2 and Scala 3. It's modelled on [Blood's own guide](https://github.com/anomalyco/blood/blob/dev/docs/guide/README.md), but starts from what you know.

The one-sentence version: Blood keeps the `R` and `E` of `ZIO[R, E, A]` in its function signatures, drops the `ZIO` value itself, and replaces the garbage collector with ownership.

| Chapter | In ZIO terms |
|---|---|
| [1. Reading Blood](1-reading-blood.md) | Scala 3 syntax, side by side |
| [2. Ownership](2-ownership.md) | No garbage collector, and what replaces `Scope` |
| [3. Effects](3-effects.md) | Life without `flatMap` and `for` |
| [4. Errors and traps](4-errors.md) | The `E` channel, and defects |
| [5. Services and layers](5-layers.md) | The `R` channel and `ZLayer` |
| [6. Concurrency](6-concurrency.md) | Fibers, `race`, timeouts and interruption |
| [7. Testing](7-testing.md) | ZIO Test, `TestClock` and `TestConsole` |
| [8. Advanced testing](8-testing-advanced.md) | `check` and `Gen`, then model checking |
| [9. Deriving code](9-deriving.md) | `derives`, `Mirror` and macros |
| [Cheat sheet](cheat-sheet.md) | ZIO to Blood, and what's missing |

Read chapter 2 early even though it's the least like ZIO. Ownership turns up in every chapter after it.

## The code is real

The examples come from files that compile and pass their tests, with Blood 0.0.26 and ZIO 2.1.28. The first time you run them, each side downloads the packages it needs.

| | Files | Run them |
|---|---|---|
| Blood | [examples/](examples/) | `cd GUIDE/examples`, then `blood test` |
| ZIO | [zio/…/guide/](../zio/src/test/scala/helloworld/guide/) | `cd zio`, then `sbt test` |

## Where to go next

[The Blood Book](https://blood-lang-book.netlify.app/) is an unofficial guide to the whole language, with lots of personality and over a thousand examples you can run in the browser. It goes much further than this one, into [shared state](https://blood-lang-book.netlify.app/systems/shared-state/), [model checking](https://blood-lang-book.netlify.app/prove/models/) and [writing your own derives](https://blood-lang-book.netlify.app/types/metaprogramming/).

Blood is pre-alpha and changes often, so expect some of this to go out of date. For the official word on any topic, run `blood guide list`, then `blood guide <topic>`.
