# 9. Deriving code

You already know `derives` from Scala 3: the compiler writes the boring code for a type by looking at its fields. Blood has it too, and you can write your own.

## Using a derive

```rust
// Blood
@derive(std.Json, Eq, Show)
pub struct Planet {
    name: str
    @std.Json(rename: "moon_count")
    moons: u64
}

test "JSON there and back" {
    let mars = Planet { name: "Mars", moons: 2 }
    let text = std.json.encode(mars)
    assert text == r#"{"name":"Mars","moon_count":2}"#
    assert std.json.decode<Planet>(text)? == mars
}
```

This is like `derives JsonCodec` in ZIO JSON, with an attribute to rename a field.

| Derive | What you get |
|---|---|
| `Eq`, `Ord`, `Hash` | `==`, `<` and use as a `Map` key |
| `Show` | Printing, and `"$planet"` in strings |
| `Copy` | [Copied freely](2-ownership.md#one-writer-or-many-readers), like a number |
| `std.Json` | JSON both ways |
| `std.Draw` | Random values for [property tests](8-testing-advanced.md#writing-your-own-generator) |

**You ask for all of these.** A Scala case class comes with `==`, `hashCode` and `toString`. A Blood struct has none of them until you derive them.

## Writing your own

Say you want to know which fields changed between two versions of a value, perhaps for an audit log. Here it is in use:

```rust
// Blood
@derive(Diff)
pub struct Profile { name: str, email: str, age: u8 }
```

```rust
// Blood
let old = Profile { name: "Ada", email: "ada@old.com", age: 36 }
let new = Profile { name: "Ada", email: "ada@new.com", age: 37 }
assert Diff.changed(old, new) == ["email", "age"]
```

It starts with a trait. `@deriver` names the function that will write the code for it:

```rust
// Blood
/// Lists the names of the fields that differ.
@deriver(derive_diff)
pub trait Diff {
    fn changed(old: Self, new: Self) -> Vec<str>
}

/// Adds `name` to the list, unless the field stayed the same.
priv fn note(move names: Vec<str>, name: str, same: bool) -> Vec<str> {
    if !same { names.push(name.clone()) }
    names
}
```

And here's that function. **It's ordinary Blood, but the compiler runs it while it compiles.** It's given a description of your type, and returns the code to add:

```rust
// Blood
/// Runs at compile time, and returns the body of `changed`.
priv fn derive_diff(s: std.meta.Schema) -> std.meta.DerivePlan {
    let .Struct { fields, .. } = std.meta.def_info(s, s.target).shape else {
        return .Refuse { field: "", reason: "Diff only works on a struct" }
    }
    let b = std.meta.builder(s)
    let old = std.meta.param(mut b, 0)
    let new = std.meta.param(mut b, 1)

    let body = quote { Vec.new<str>() }
    for field in fields {
        let name = field.name
        body = quote { note($body, $name, $old.$(name) == $new.$(name)) }
    }
    std.meta.emit_one(b, "changed", .Default, body)
}
```

1. **Look at the type.** `def_info` says what shape it is and lists its fields. If it isn't a struct, `.Refuse` turns your message into a compile error.
2. **Build the code.** `quote { ... }` is a piece of code that isn't run now, like `'{ ... }` in a Scala 3 macro. `$` puts something into it, like Scala's `${ ... }`. The loop starts with an empty list and wraps one more `note` call around it for each field.
3. **Hand it back.** `emit_one` says that this is the body of `changed`.

## Seeing what it wrote

You don't have to imagine the result. Ask for it, from the `GUIDE/examples` folder:

```sh
blood show --expanded guide.deriving.Profile
```

```text
impl Diff for Profile {
    fn changed(v0: Profile, v1: Profile) -> std.Vec<str> {
        note(note(note(std.Vec.new<str>(), "name", v0.name == v1.name), "email", v0.email == v1.email), "age", v0.age == v1.age)
    }
}
```

It works for the built-in derives too, and it's the first thing to try when a derive surprises you.

## The same thing in Scala 3

```scala
// Scala 3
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
```

Scala's is shorter, because a case class can already list its own fields while the program runs. That's also the main difference:

| | This Scala version | Blood |
|---|---|---|
| When it goes through the fields | Each time you call `changed` | Once, while compiling |
| What it compares | Values of any type, using `!=` | Each field with its own type |
| A field that can't be compared properly | Compiles. An `Array`, for example, is compared by reference. | Doesn't compile |

Scala can work field by field at compile time too, with `summonInline` or a macro. Blood gives you only the one way, but it's a loop, not type-level programming.

If a field has no `Eq`, Blood's error says what's missing and how to fix it:

```text
trait_impl: no impl of `std.Eq` for `guide.deriving.Address`
hint: add `@derive(std.Eq)` on `guide.deriving.Address`
```

## When to write one

Write a derive when several types need code that follows from their fields: codecs, database rows, audit logs. For anything else, a generic function is easier to read.

Next: the [cheat sheet](cheat-sheet.md). Full code: [deriving.blood](examples/deriving.blood), [DerivingSpec.scala](../zio/src/test/scala/helloworld/guide/DerivingSpec.scala).
