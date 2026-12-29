This is a Blood package (`package.blood` + `.blood` files).
Run `blood guide` for syntax/laws, `blood guide std` for typed stdlib signatures, and `blood guide list` for all topics.
Run `blood check` and `blood test` after edits (both auto-sync disk).

## The look

The documentation follows [blood-lang.org](https://blood-lang.org), with the same style as [Bloodwarden](https://github.com/fancellu/bloodwarden/blob/main/AGENTS.md#the-look): read its rules for colours, type, stamps, bars, boxes, wording and badges. GitHub allows no styling in Markdown, so the look lives in pictures and badges, and the Markdown stays plain.

Each picture in `docs/` is a web page and a photograph of it, sharing `docs/style/blood.css`. Edit the `.html`, never the `.png`, then draw them all again and look at them:

```sh
python tools/draw_docs.py
```

What is particular to this repo:

- The banner's cat is the real output of `kitty.blood`. To change it, change the program. It's our own cat: don't make it look like Sanrio's.
- The dotted code in the guide's banner is real code from `GUIDE/examples/errors.blood`.
- In diagrams, gold is the world outside the program, such as the real clock and console.
- The sizes in `docs/size.html` are measured on the starter that `blood new` makes, not on this program. Measure them again after upgrading Blood, and update the alt text in `README.md`.
