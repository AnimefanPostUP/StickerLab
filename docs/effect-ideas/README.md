# Effect ideas: 1103 new, unique effects

A backlog of effects that are not in StickerLab yet. Every `ENUM_NAME` was checked against the current
`EffectType` enum (about 1,490 names) and against the other files here: no name is used twice.
Backgrounds have no enum name; they are new style names for `EffectType.BACKGROUND`.

| File | Groups | Count |
|---|---|---|
| [01-color.md](01-color.md) | Color | 85 |
| [02-filter.md](02-filter.md) | Filters | 85 |
| [03-stylize-material.md](03-stylize-material.md) | Stylize 120, Material 80 | 200 |
| [04-light-distort.md](04-light-distort.md) | Light & shape 128, Distort 85 | 213 |
| [05-transition-overlay.md](05-transition-overlay.md) | Transitions 80, Overlay 90 | 170 |
| [06-camera-reaction-meme.md](06-camera-reaction-meme.md) | Camera 70, Reactions 70, Meme 60 | 200 |
| [07-text.md](07-text.md) | Text | 70 |
| [08-background.md](08-background.md) | Backgrounds | 80 |

Each entry reads **Title** · `ENUM_NAME` · kernel kind — description. The kernel kind (recolor, warp, mask, field, pass,
draw) is a suggestion for the builder in `docs/adding-effects.md`. To build one: append the enum name to the `// ---- ext`
block in `data/EffectSpecs.kt`, add a file in `anim/ext/`, and register it in `ExtRegistry.kt`.

A ✅ before an entry marks an idea that is built (in `anim/ext/`, with its GPU port). "→ TYPE › Variant" after it: it became that
variant of an effect several ideas share (no variant: the effect as it is added); "was there": an older effect already did it. Ideas
07 and 08 are the Text effects and the Background effect's styles.

[09-extend.md](09-extend.md) is a different list: 30 effects that are there already and what could be added to them.

Ideas are sketches. Some will need a smaller scope or a merge with a near neighbor once built.
