# blood-helloworld

Me playing around with [Blood](https://github.com/anomalyco/blood), coming from Scala FP. Not a real project.

Set up with Blood 0.0.26 on Windows. Blood is pre-alpha, so any of this may change.

New to Blood but know ZIO? [Blood vs ZIO](BLOOD_VS_ZIO.md) is a quick overview, and the [guide](GUIDE/README.md) has the details.

## Experiments

- [greeter.blood](greeter.blood): a service with a live and a test layer, like `ZLayer`. The live layer depends on the clock, and the tests move time forward.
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

`blood build` is already a release build; `--dev` gives a quick unoptimized one. Sizes for the starter hello world, with 0.0.26:

| Options | Size |
|---|---|
| `--dev` | 316 KB |
| default | 110 KB |
| `--lto full` | 96 KB |
| `--opt s` | 87 KB |
| `--opt z` | 84 KB |
| `--opt s --lto full` | 73 KB |
| **`--opt z --lto full`** | **69 KB** |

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
- Clang and `lld-link` come from `scoop install llvm`.
- The Claude Code skill in `~/.claude/skills/blood` is a copy. After upgrading, replace it with `%LOCALAPPDATA%\Programs\Blood\share\blood\skill`.
- `blood guide list` shows the offline docs.
