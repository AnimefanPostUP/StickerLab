# Adding an effect (quick recipe for agents)

Read `EFFECTS-GUIDE.md` (repo root) for the full rules; this is the short path. Paths are relative to
`core/src/main/java/com/subspace/stickerlab/` (`anim/`, `data/`, `gif/`) and `app/src/main/java/com/subspace/stickerlab/` (`ui/`). New effects live in **`anim/ext/`**, apart from the
older `GenFx*.kt` sets.

## 3 steps

1. **Name** — append `MY_EFFECT,` to the `// ---- ext` block at the end of `enum class EffectType`
   (`data/EffectSpecs.kt`). Names are saved in projects: never rename or remove one.
2. **File** — create `anim/ext/MyEffectFx.kt` (template below), one `internal fun GenReg.myEffectFx()`
   per file; several `fx(...)` calls per file are fine.
3. **Register** — add `myEffectFx()` to `GenReg.extFx()` in `anim/ext/ExtRegistry.kt`.

The effect then shows up in the add menu under its group's section (`EffectGroup`: COLOR, FILTER,
STYLIZE, MATERIAL, LIGHT, DISTORT, TRANSITION, OVERLAY, CAMERA, REACTION, MEME). Optional: list it in
`data/MenuCategories.kt` (`put(FxCat.X, ...)`) to place it in a specific section, and in
`ScreenSpace.TYPES` to put it on the screen (frame) instead of the element.

## Template (compiles; a Recolor kernel)

```kotlin
package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType

internal fun GenReg.myEffectFx() {
    fx(
        EffectType.MY_EFFECT, "Example tint", EffectGroup.COLOR,
        "Pulses the element toward a color, a few times per loop.",       // shown in the menu
        listOf(amount("Strength", 0.6f), speed("Pulses / loop", 1, 6, 2)), // settings (sliders)
        recolor {                                                          // kernel: runs once per frame
            val k = amt * pulse(n); val tint = col("tint")                 // prepare values here
            PixFn { c, _, _ -> mixRgb(c, tint, k) }                        // per pixel: c = ARGB in, ARGB out
        },
        colors = listOf(col("tint", "Tint", 0xFFFF4080)),
    )
}
```

## Kernel kinds (`GenK`, `anim/GenFxCore.kt`)

| Builder | Per-pixel function / body | Use for |
|---|---|---|
| `recolor { PixFn }` | `(c, x, y) -> ARGB` | color grades, tints |
| `warp { WarpFn }` | `(x, y, o)`: set `o[0],o[1]` = source point, `o[2]` alpha ×, `o[3]` light | distortion |
| `mask { MaskFn }` | `(x, y) -> 0..1` visibility | reveals, cutouts |
| `field(res) { FieldFn }` | `(x, y) -> ARGB` overlay at low res | glows, backdrops |
| `pass { PassFn }` | `run(src: IntArray, dst: IntArray)` free pixel pass | blurs, outlines, anything needing neighbours |
| `draw { c, p -> Boolean }` | Android `Canvas` drawing; return false = nothing drawn | decals, particles, overlays |

Return `null` (maker) or `false` (draw) when the effect does nothing at these settings.

## `fx(...)` arguments

`fx(type, label, group, description, params, kernel, colors = [], blend = REPLACE, clip = true, anchor = null, text = null, direction = null)`

Param builders: `f(key,label,min,max,def)` float · `n(...)` int · `ch(key,label,def,"A","B")` choice ·
`b(key,label,def)` toggle · `amount()` · `speed()` · `size()` · `seed()` · `ang()` · `soft()` ·
`hold()` · `dir()` · `lineW()`/`lineSoft()` (for effects that `stroke(...)`). Colors: `col(key,label,0xAARRGGBB)`.
Inside a kernel read them with `p("key")`, `i("key")`, `col("key")`; `amt`, `sp`, `n`, `seed` are preset.

## Available in a kernel (`Gx`)

Time: `t` (0..1 loop), `pulse(k)`, `osc(k)`, `step(s)`, `tnoise`, `loopNoise`. Space: `w h u rad cx cy bounds`
(**size things with `u`/`rad`, never fixed px**). Noise: `noise fbm vor hash`. Color: `rgb mix mixRgb fade withA
sat hueRot hsv fromHsv lum`. Shape: `heightOf normal diffuse specular`, `Px.distance/blur/sample`.
Drawing: `fill stroke star heart cloud text`. Helpers from older sets are `internal` and reusable
(e.g. `over14`, `overPx`, `ball14`).

## Rules that break the app if ignored

- **Seamless loop:** motion repeats a whole number of times per loop (`k` integer). t=0 and t=1 must match.
- **Deterministic:** randomness only via `hash`/`noise`/`seed`; never `Random()` or wall-clock time.
- **No per-pixel allocation;** allocate in the maker. Never throw; clamp and guard divisions.
- **Never change** an existing enum name, param key or color key. New params need back-compatible defaults.
- **Built on the frame before?** (water, smoke…) Frames are drawn in any order, so keep nothing between them: write a
  `SimRun` and read it through `LoopSim.of(key) { … }` (`anim/LoopSim.kt`, used in `ext/SimFx.kt`). It runs loops ahead until
  the start is forgotten, keeps one loop and closes its seam. Put only settings into the key, no places or sizes in pixels.
- A GPU (AGSL) port is optional — the CPU kernel is the reference (`GpuPasses*.kt`/`GpuRecolors*.kt`, see §5 of the guide).

## Verify

```
export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-17.0.21.10002-hotspot"
./gradlew :app:testDebugUnitTest --tests "*MoreEffectsTest*" --tests "*RenderCheckTest*"
```
`newEffectsHaveSpecs` / `everyNewEffectDraws` cover new `EffectType`s automatically. Skip `:desktop`.

## Preview it: FX Tester (Windows)

A small window that renders only the effects in `anim/ext/` (no editor, no project). Run
`fxtester.bat` (or `./gradlew :fxtester:run`): a dialog lists the files of `anim/ext/` with
checkboxes (multi-select, remembered between runs); only the ticked files are compiled in. Then pick an
effect on the left, play / scrub the loop, change its settings on the right, switch the background, or
load your own picture. Errors thrown by an effect show under the preview.

- `./gradlew :fxtester:run -PfxAll` skips the dialog (all files).
- `./gradlew :fxtester:run -PfxAll "-PappArgs=--shot out.png"` renders each selected effect once into a PNG and exits (no window; good for agents).
- CPU path only (the reference implementation); GPU ports are not tested here. Effect colors use their defaults.
- The `EffectType` name from step 1 must exist in the enum even for files you leave unticked.

## Importing shaders instead

For a Shadertoy / GLSL shader there is no Kotlin to write: see `docs/shader-import.md` (the import button in the Effects tab).
