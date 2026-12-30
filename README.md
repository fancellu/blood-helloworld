<p align="center">
  <img src="docs/banner.png" width="100%" alt="Blood Hello World: a small program in Blood, and the same one in ZIO, then a guide from one to the other. A hatched cat with a red collar raises a paw to say hello.">
</p>

<p align="center">
  <a href="https://github.com/anomalyco/blood"><img alt="Written in Blood 0.0.28" src="https://img.shields.io/badge/blood-0.0.28-dc1f3a?style=flat-square&labelColor=161616"></a>
  <a href="zio/"><img alt="The same program in ZIO 2.1.28" src="https://img.shields.io/badge/zio-2.1.28-dc1f3a?style=flat-square&labelColor=161616"></a>
  <a href="GUIDE/README.md"><img alt="A guide in 9 chapters" src="https://img.shields.io/badge/guide-9%20chapters-dc1f3a?style=flat-square&labelColor=161616"></a>
  <a href="LICENSE"><img alt="MIT licence" src="https://img.shields.io/badge/licence-MIT-dc1f3a?style=flat-square&labelColor=161616"></a>
</p>

<p align="center">
  <a href="GUIDE/README.md"><b>Guide</b></a> ·
  <a href="BLOOD_VS_ZIO.md">Blood vs ZIO</a> ·
  <a href="zio/README.md">Side by side</a> ·
  <a href="GUIDE/cheat-sheet.md">Cheat sheet</a> ·
  <a href="#build-a-small-exe">Size</a>
</p>

Me playing around with [Blood](https://blood-lang.org), coming from Scala FP. Not a real project.

Set up with Blood 0.0.28 on Windows. Blood is pre-alpha, so any of this may change.

New to Blood but know ZIO? [Blood vs ZIO](BLOOD_VS_ZIO.md) is a quick overview, and the [guide](GUIDE/README.md) has the details.

## Experiments

- [greeter.blood](greeter.blood): a service with a live and a test layer, like `ZLayer`. The live layer depends on the clock, and the tests move time forward.
- [kitty.blood](kitty.blood): draws the cat at the top of this page. `blood run blood_helloworld.kitty.main` prints it in the terminal.
- [zio/](zio/): the same program in ZIO 2.1.28, with a side-by-side comparison.

## Everyday commands

```sh
blood test     # while editing
blood check    # before calling it done
blood lint
blood run
```

## Build a small exe

```sh
blood build --opt z --lto full -o hello.exe
```

`blood build` is already a release build; `--dev` gives a quick unoptimized one. Sizes for the starter hello world, with 0.0.28:

<img src="docs/size.png" width="100%" alt="Size of hello.exe by blood build options. --dev: 314 KB. No options: 110 KB. --lto full: 96 KB. --opt s: 86 KB. --opt z: 83 KB. --opt s --lto full: 72 KB. --opt z --lto full: 69 KB, 4.6 times smaller than --dev.">

`--opt z` favours size over speed. For heavy computation, use `--lto full` on its own.

### Sharing the exe

- It needs a CPU with AVX2. For older PCs, run `$env:BLOOD_CPU = "x86-64"` in PowerShell before building.
- It needs the Visual C++ runtime (`VCRUNTIME140.dll`), which a fresh Windows install may not have.

## Coming from Scala

Rough equivalents, not exact ones:

| Scala | Blood |
|---|---|
| `R` in `ZIO[R, E, A]` | `needs { std.sys.Fs }` |
| `E` in `ZIO[R, E, A]` | `fails { std.sys.IoError }` |
| `ZLayer` and `.provide` | `layer` and `provide { ... } { ... }` |
| `derives` | `@derive(...)` |
| `Some(x)` / `None` | `.Some(x)` / `.None` |
| `opt.getOrElse(x)` | `opt ?? x` |
| `xs.filter(x => x.ok)` | `xs.filter { x => x.ok }` |

The big differences:

- Effects run directly, with no `IO` value or `for` comprehension. A `?` after a call passes its error up.
- There is no garbage collector. Parameters borrow by default; `mut` allows changes and `move` hands over ownership.

## Setup notes

- Blood is in `%LOCALAPPDATA%\Programs\Blood`. To upgrade on Windows, run the [installer](https://github.com/anomalyco/blood/blob/HEAD/tools/install/install.ps1) again.
- Both packages are pinned to one Blood version, so Blood won't run them after an upgrade until you move the pins. Run `blood toolchain use X.Y.Z` here and in `GUIDE/examples`, then `blood pkg update` in `GUIDE/examples`.
- Clang and `lld-link` come from `scoop install llvm`.
- The Claude Code skill in `~/.claude/skills/blood` is a copy. After upgrading, replace it with `%LOCALAPPDATA%\Programs\Blood\share\blood\skill`.
- `blood guide list` shows the offline docs.

## Licence and credits

MIT: see [LICENSE](LICENSE).

This is an independent project, not affiliated with Anomaly, who make Blood, or with ZIO. The pictures follow the look of [blood-lang.org](https://blood-lang.org) and use its typefaces, [OpenMono](docs/style/fonts/OpenMono-OFL.txt) and [Anton](docs/style/fonts/Anton-OFL.txt), both under the SIL Open Font License.
