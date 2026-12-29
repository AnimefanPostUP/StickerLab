# Writing effects and shaders for Sticker Lab

Instructions for AI agents (and people) who add or change visual effects. Read all of it before
writing code. Paths are relative to `core/src/main/java/com/subspace/stickerlab/` (`anim/`, `data/`, `gif/`) and `app/src/main/java/com/subspace/stickerlab/` (`ui/`).

---

## 1. Hard requirements (an effect that breaks one of these is wrong)

1. **It loops seamlessly.** Every frame is rendered from the loop time `t` (0..1). Everything that
   moves must repeat a **whole number** of times per loop: use `sin(TAU * k * t)` with integer `k`,
   `frac(k * t)`, `Gx.osc`, `Gx.pulse`, `Gx.step`, `Gx.tnoise`, `Gx.loopNoise`. Never use wall-clock
   time, frame counters, `Random()` without a fixed seed, or non-integer speeds. Frame `t = 0` and
   `t = 1` must look identical (checked by `RenderCheckTest.loopIsSeamless`).
2. **It is deterministic.** Same settings + same `t` + same seed = same pixels. Randomness comes
   from `hash01(...)` / `Gx.hash(...)` / `Px.noise` with `m.i("seed")` and `ctx.seed` mixed in
   (`Gx.seed` already does this).
3. **It has a CPU version.** The CPU path is the reference and the only path on the desktop build
   (`desktop/` excludes `GpuEffects.kt`) and for previews (`PreviewGifs`, `CpuTry`). A GPU shader is
   an optional *port* of the CPU version, never the only implementation.
4. **The GPU port matches the CPU version.** Same formulas, same parameters, same per-frame values
   (compute them once in Kotlin from `Gx`, exactly as the CPU kernel does). Only noise may differ
   (shaders use a float hash, see §5).
5. **It is resolution independent.** Sizes are relative to the element, never fixed pixel counts:
   multiply by `Gx.u` (`ctx.unit`, the element's size unit), `Gx.rad` or `bounds` sizes. The same
   project is rendered at 128 px (previews), editor size and export size.
6. **It never throws and never draws garbage alpha.** Clamp channels, guard divisions
   (`coerceAtLeast(1f)`, `max(x, 1e-6)`), return `null` from a kernel maker / `false` from a draw
   kernel when the effect does nothing at these settings (e.g. strength 0).
7. **Stored names are forever.** Effects are saved as `EffectType` enum *names* and parameter / color
   *keys* inside project JSON and prefabs. Never rename or remove an `EffectType` entry, a param key or a
   color key; never change the meaning of a stored value range. Add new entries at the **end** of the
   current set block in `enum class EffectType` (`data/EffectSpecs.kt`). New params must have defaults that
   reproduce the old look.
8. **It is fast enough.** No allocation per pixel (no `FloatArray`, `PointF`, lambdas or boxing in
   the inner loop; allocate in the kernel maker, which runs once per frame). Borrow big arrays from
   `ScratchPool` and give them back (`Gx.lent` / `giveBack`). Pixel-by-pixel effects are
   automatically treated as heavy (`GenFx.heavy`); hand-written heavy ones go in `EffectSpecs.HEAVY`.

---

## 2. Where things live

| What | File |
|---|---|
| `EffectType` enum (all effect ids), `EffectSpec`, `ParamSpec`, `EffectGroup`, `TrackHint`, `DirSpec` | `data/EffectSpecs.kt` |
| Specs of the older hand-written effects | `data/EffectSpecs.kt`, `data/MoreEffectSpecs.kt`, `data/AddedSpecs.kt` |
| Add-menu category / tab of an effect, Screen-space defaults | `data/MenuCategories.kt` (`FxCategories`, `ScreenSpace`) |
| Effect instance in a document (`Effect`: `p(key)`, `i(key)`, `c(key)`) | `data/Scene.kt` |
| **Kernel engine** (use this for new effects) | `anim/GenFxCore.kt` (`GenK`, `Gx`, `GenReg`, `drawGen`) |
| Kernel effects by family | `anim/GenFxColor.kt`, `GenFxStyle.kt`, `GenFxWarp.kt`, `GenFxLight.kt`, `GenFxTransition.kt`, `GenFxOverlay.kt`, `GenFxMeme.kt`, `GenFx5.kt`, `GenFxDecals*.kt`, `GenFxFire.kt`, `GenFxSmear.kt` |
| Older hand-written effects (canvas drawing / `pixelOp`) | `anim/EffectRenderer.kt`, `anim/MoreEffects.kt` and the `*Fx.kt` files it dispatches to |
| Pixel helpers for CPU passes (`Px.sample`, `Px.distance`, `Px.blur`, `Px.noise`, `Px.fbm`, …) | `anim/MoreEffects.kt` |
| Shared shader uniforms + AGSL helper library | `anim/GpuGen.kt` (`UNIFORMS`, `LIB`, `Port`, `common`) |
| GPU ports: recolors / masks | `anim/GpuRecolors.kt` → `GpuRecolorsColor.kt`, `GpuRecolorsMore.kt` |
| GPU ports: warps | `anim/GpuPorts.kt` (`warp`), `anim/GpuWarps.kt` |
| GPU ports: passes | `anim/GpuPasses.kt` (`PLIB`) → `GpuPassesPorts.kt`, `GpuPassesDist.kt` (distance fields), `GpuFireSmear.kt` |
| Shader compile + CPU fallback | `GpuPorts.make` |
| Edge clamping for full-frame layers | `anim/EdgeClamp.kt` |
| Chaining distortions as shaders | `anim/ShaderChain.kt` |
| Effect editor UI (sliders are generated from specs) | `ui/editor/EffectsPanel.kt`, `ui/editor/EffectEditors.kt` |
| Ideas backlog (check before inventing a duplicate) | `IDEAS-effects.md` |

---

## 3. Adding a new effect (the normal path: a GenFx kernel)

New effects are **kernels** run by the shared engine in `GenFxCore.kt`, not new drawing code in
`EffectRenderer`. Steps:

1. **Check it does not exist.** Search `EffectType` and `IDEAS-effects.md` (the ideas file lists what is
   *not* in the app yet; remove an idea from it when you implement it).
2. **Add the id** to `enum class EffectType` in `data/EffectSpecs.kt`, at the end of the newest set block
   (or start a new commented block: `// ---- ninth set: … (anim/GenFxXxx.kt) ----`).
3. **Register it** with `fx(...)` inside a `GenReg.xxxFx()` extension function in the matching
   `anim/GenFx*.kt` file. A new file needs its function called in `GenFx.defs` (`GenFxCore.kt`).
4. **Pick its menu category** in `FxCategories` (`data/MenuCategories.kt`): add it to the list of the
   section (`FxCat`) it belongs with, next to similar effects (the list order is the menu order).
   Each `FxCat` sits on a page (`FxPage`: the add menu's sub navbar, e.g. Effects › Outline) of a
   tab. Unlisted effects fall back to a section picked by their `EffectGroup`. If it belongs on the screen by default (lens / frame overlays), add it to
   `ScreenSpace.TYPES`.
5. **Optionally port it to the GPU** (§5). Unported kernels still work on the GPU renderer (it reads
   the layer back and runs the CPU kernel), just slower.
6. **Run the tests** (§7) and look at the contact sheets.

### 3.1 The `fx(...)` call

```kotlin
internal fun GenReg.myFx() {
    val C = EffectGroup.COLOR
    fx(
        EffectType.MY_EFFECT, "My effect", C,
        "One sentence a user understands (Speed: what the speed setting does).",
        listOf(amount(def = 0.8f), f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), ang(), speed("Waves", -6, 6, 1), seed()),
        recolor { /* kernel maker, see 3.3 */ },
        colors = listOf(col("color", "Tint", 0xFFFF3B6B)),
        // blend = ModBlend.REPLACE, clip = true, anchor = "Center", direction = FLAME_DIR
    )
}
```

- **Label**: short, Title-less sentence case ("Hue wave", not "HUE WAVE").
- **Description**: one plain sentence; if a setting changes meaning, explain it in parentheses.
- **Parameter helpers** (in `GenReg`): `f` float, `n` int, `ch` choice, `b` bool, `col` color,
  `amount`, `speed`, `ang`, `size`, `seed`, `hold`, `soft`, `dir`, `reveal` (transitions).
- **Reuse the standard keys** so links, copy/paste, speed curves and the UI work everywhere:
  `amount` (strength 0..1), `speed` (whole repeats per loop; negative = reverse; 0 = still),
  `angle`, `size`, `seed`, `hold`, `soft`, `dir` + `rot`, `color`. An effect with a `speed` param is
  automatically "timed" (accepts a speed curve).
- **`TrackHint`** picks the illustrated slider track (`HUE`, `SATURATION`, `ANGLE`, `WIDTH`, …).
- **`visible = { k -> … }`** on a `ParamSpec` hides a slider unless another value matches.
- **Defaults must look good** on a typical sticker: the effect is visible immediately when added and
  previews are rendered with defaults.

### 3.2 Choosing the kernel kind

| Kind | Use for | Signature | CPU cost |
|---|---|---|---|
| `recolor` | per-pixel color change, no neighbours | `PixFn { c, x, y -> newArgb }` | cheap |
| `mask` | per-pixel visibility (wipes, reveals) | `MaskFn { x, y -> 0f..1f }` | cheap |
| `warp` | take the pixel from another place (distortions) | `WarpFn { x, y, o -> o[0], o[1] = source; o[2] = alpha factor; o[3] = light added }` | medium |
| `field` | an overlay computed at low resolution (`res`, default 200) and scaled up | `FieldFn { x, y -> overlayArgb }` | cheap |
| `pass` | anything reading neighbours (blur, edges, distance, sorting) | `PassFn { src, dst -> }` | heavy |
| `draw` | vector drawing: decals, particles, text, shapes | `draw { c, p -> drewSomething }` | cheap |

Prefer the **least powerful** kind that works: recolor/mask/warp port cleanly to the GPU and can be
chained as shaders (`ShaderChain`); warps and masks are also "procedural", so on a Background they
follow the camera without edges (`ScreenDefault.procedural`).

### 3.3 Writing the kernel

The lambda passed to `recolor { }`, `warp { }` etc. is the **maker**: it runs once per frame with a
`Gx` receiver. Do all per-frame work there (read settings, compute animated values, build tables),
then return the per-pixel function, or `null` if nothing would change.

```kotlin
recolor {
    if (amt <= 0f) return@recolor null                       // nothing to do
    val a = Math.toRadians(p("angle").toDouble())
    val ca = cos(a).toFloat(); val sa = sin(a).toFloat()    // per frame, not per pixel
    val len = p("size") * u                                  // relative to the element
    PixFn { c, x, y -> hueRot(c, 70f * amt * sin(TAU * ((x * ca + y * sa) / len - sp * t))) }
}
```

What `Gx` gives you (see `GenFxCore.kt` for all of it):

- **Settings**: `p(key)`, `i(key)`, `col(key)`, `amt` (= `amount`), `sp` (speed, signed), `n` (|speed|, ≥ 1), `seed`.
- **Geometry** (layer pixels): `w`, `h`, `u` (unit), `ctr`/`cx`/`cy` (the effect's anchor or the
  element's center), `rad`, `bounds` (element), `frame`, `anchorAt(fx, fy)`.
- **Time**: `t`, `pulse()`, `osc(k, ph)`, `step(steps)`, `tnoise(k, s)`, `loopNoise(x, y, k)`, `rev` (transitions: shown 0..1, coming in?).
- **Math / noise**: `fr`, `cl`, `sm` (smoothstep), `lerp`, `hash`, `noise`, `fbm`, `vor` (Voronoi), `easeOutBack`.
- **Colors** (straight ARGB ints): `A/R/G/B`, `rf/gf/bf`, `lum`, `rgb(a, r, g, b)` (clamps), `mixRgb`,
  `mix`, `withA`, `fade`, `sat`, `hueRot`, `hsv`/`fromHsv`, `hueDist`, `grad3`.
- **Shape from alpha**: `heightOf`, `normal`, `diffuse`, `specular`, `blockAvg`, `at`, `sample`.
- **Drawing**: `star`, `heart`, `cloud`, `text`, `fill(p, color)`, `stroke(p, color, width)`.

Pixel conventions on the CPU:

- `PixFn` gets the pixel **straight** (not premultiplied) ARGB and its integer position; transparent
  pixels are skipped for you. Return straight ARGB.
- `WarpFn`/`MaskFn`/`FieldFn` get the pixel **center** (`x + 0.5`, `y + 0.5`).
- In a `pass`, `src`/`dst` are straight ARGB `IntArray`s of `w * h`; `dst` starts transparent. Do not
  keep references to them after the pass.
- Allocate scratch arrays inside the maker, outside the `PixFn`. Shared mutable scratch (like
  `FloatArray(3)` for `hsv`) is fine because a kernel runs on one thread per frame.

### 3.4 Draw kernels (decals, overlays)

- Place things relative to `bounds`, `ctr` and `u`; use `anchorAt(fx, fy)` so the user's anchor
  overrides the default spot (e.g. `anchorAt(0.5f, 0f)` = top center for hats).
- Use the `Paint` you are given; reset it through `fill`/`stroke`/`text`. Antialiasing on.
- Return `false` if nothing was drawn.
- Things that fly off and come back must wrap within one loop (e.g. position `fr(base + k * t)`).

### 3.5 Directional effects

Fire, glow and smear effects are written going **up** only; add `*dir()` to the params and
`direction = FLAME_DIR` and the renderer turns them (`DirSpec`). Do not hand-code the four directions.

---

## 4. Older hand-written effects

Effects in `EffectRenderer.kt` / `MoreEffects.kt` / `*Fx.kt` are drawn with `Canvas` code or
`pixelOp(ctx, c) { src, dst -> }`. Only touch these to fix or extend them. When adding an option to
one, give it a default equal to the current look, and add a case to
`MoreEffectsTest.addedOptionsChangeTheirEffect` proving the option changes the render.

---

## 5. GPU shaders (AGSL ports)

The GPU renderer (`GpuEffects`, Android only) draws with Android `RuntimeShader` (AGSL, a GLSL ES
subset). A port is optional but makes pixel effects much faster (no read-back, no Kotlin pixel loop).

### 5.1 How a port is built

A port is `GpuGen.Port(body, decl = "", set = { g -> … })`:

- `body`: AGSL code pasted into a template function (see below).
- `decl`: extra global declarations: uniforms, helper functions, uniform arrays.
- `set`: a `RuntimeShader.(Gx) -> Unit` that sets the port's own uniforms **with the same per-frame
  values the CPU maker computes**.

Every generated shader gets `GpuGen.UNIFORMS` (set by `common`):

```
uniform shader content;   // the layer (premultiplied)
uniform float2 ctr;       // Gx.cx, Gx.cy
uniform float rad;        // Gx.rad
uniform float u;          // Gx.u
uniform float t;          // loop time
uniform float sp;         // speed (signed)
uniform float amt;        // amount
uniform float seed;       // GpuPorts.seedF(Gx.seed), small float
uniform float4 bnd;       // bounds: left, top, right, bottom
uniform float4 A, B, C;   // free slots for the port (zeroed first)
```

and `GpuGen.LIB`: `T` (= TAU), `PI`, `hsh`, `vnoise`, `ghash`, `gnoise`, `gfbm`, `turn`, `turnsOf`,
`vor`, `lum`, `sat`, `hueRot`, `rgb2hsv`, `hsv2rgb`, `hueDist`, `frontAngle`.

Templates by kind (write only the body):

| Kind | Register in | Body is the inside of | Inputs → output |
|---|---|---|---|
| recolor | `GpuRecolorsColor.RECOLORS` / `GpuRecolorsMore.RECOLORS` | `float4 recolor(float4 c, float x, float y)` | `c` straight rgba 0..1, `x,y` = `floor(p)` → straight rgba |
| mask | `…MASKS` | `float mask(float x, float y)` | pixel center → 0..1 |
| warp | `GpuWarps` `PORTS` (or `GpuPorts.warp` for special ones) | `float4 warp(float x, float y)` with `float4 o = float4(x, y, 1, 0)` predeclared | set `o.xy` source, `o.z` alpha factor (≤ 0 = nothing), `o.w` light added |
| pass | `GpuPassesPorts.PORTS` (distance-field passes: `GpuPassesDist`) | `half4 main(float2 p)` with `x`, `y` predeclared | return **premultiplied** `half4`; use `o4(rgb, a)` for straight input |

Pass bodies also get `GpuPasses.PLIB` and `uniform float2 wh` (layer size): `here(p)`, `at(x, y)`
(0 outside), `atc` (clamped), `smp` (bilinear), `blockAvg`, `sobel`, `blurLum`, `unp`, `o4`, `sm`,
`pfbm` (= `Px.fbm`).

Example (recolor port of the kernel in §3.3):

```kotlin
EffectType.MY_EFFECT to rc("""
    float q = sin(T * ((x * A.x + y * A.y) / A.z - sp * t));
    return float4(hueRot(c.rgb, 70.0 * amt * q), c.a);""") { g ->
    val a = Math.toRadians(g.p("angle").toDouble())
    f4("A", cos(a).toFloat(), sin(a).toFloat(), (g.p("size") * g.u).coerceAtLeast(1f))
},
```

### 5.2 AGSL rules (the driver rejects or miscompiles otherwise)

- **No integer bit operations** (`&`, `|`, `<<`, `^`), so no integer hashes: use `hsh`/`ghash`/`vnoise`.
  The GPU pattern may differ from the CPU's `hash01` pattern; it must be the same *kind* of pattern.
- **Loops need constant bounds**: `for (int i = 0; i < 16; i++) { if (i >= n) break; … }`. Keep loop
  counts small (taps per pixel cost a lot); sample sparsely for big radii (see `blurLum`, `hitBelow`).
- **Keep values small**: floats lose precision; pass seeds via `GpuPorts.seedF`, keep coordinates in
  layer pixels, avoid huge time × frequency products (wrap them in Kotlin with `fr`).
- `content.eval(p)` takes **pixel-center** coordinates and returns **premultiplied** color; divide by
  `a` (or use `unp`) before color math, multiply back on return.
- Write float literals with a dot (`1.0`, not `1`) and convert ints explicitly (`float(i)`), as the
  existing ports do; mixed int/float expressions are a common reason a shader fails to compile.
- Uniform arrays have a fixed size (`uniform float4 rects[16];`); declare them in `decl`.
- Colors as uniforms: `color4("name", argbInt)` gives straight `float4(r, g, b, a)`.
- Do not use `uniform shader content` yourself in a new template; the templates declare it.
  `EdgeClamp` rewrites `content.eval(` for full-frame layers, so always read the layer through
  `content.eval` (or the PLIB readers), never through another shader name.
- Prefer moving per-frame constants into Kotlin (`A`, `B`, `C`, own uniforms) over recomputing them per pixel.

### 5.3 Compile failures and checks

- `GpuPorts.make` compiles the shader; if it throws, the source is remembered as failed, a warning is
  logged under tag `GpuPorts`, and the effect is **drawn on the CPU** from then on. A broken port is
  therefore silent for users: check the log.
- Debug builds run `GpuGen.selfCheck()` at start: `adb logcat -s GpuPorts` shows
  `self check: N of M shaders compile, not: [...]`. A new registry must add its `sources()` there.
- Shader parsing costs time; sources are cached per type. Slow parses (> 3 ms) are logged under
  `StickerLabPerf`. Keep sources short and share helpers.

---

## 6. Behaviour the renderer adds (do not reimplement)

- **Blend mode, opacity, clip to the element, anchor, per-particle mode**: handled by `EffectRenderer`
  from `EffectSpec.blend` / `clip` / `anchorLabel` and the user's settings.
- **Speed curves** (time warping): applied to `t` for "timed" effects.
- **Screen space**: whether an effect is drawn after the camera (`ScreenDefault`, `ScreenSpace`).
- **Direction turning** (`DirSpec`).
- **Exact distortion chains** (`ShaderChain`): consecutive warps/recolors are plugged together as
  shaders in exports.
- **Performance mode**: skips heavy effects in the preview.
- **Links / copy / paste / prefabs**: work automatically through param keys.
- **Text-letter effects** (`EffectGroup.TEXT`) are a different system (`TextFx*`, `MoreTextSpecs*`); this
  guide is not for them.

---

## 7. Testing (required before you report done)

```bash
export JAVA_HOME="$LOCALAPPDATA/Programs/Temurin-21"
./gradlew testDebugUnitTest      # Android unit tests (Robolectric, native Skia, CPU path)
./gradlew :desktop:test          # the same tests against the desktop graphics layer
```

- `RenderCheckTest` checks seamless loops, renders every effect in a scene, and writes contact
  sheets to `app/build/render-check/`. **Open the PNGs and look at your effect**; a test that passes
  with an invisible or ugly effect is not done.
- `MoreEffectsTest` renders effects at several `t` and checks they have specs and valid alpha.
- Add a test case if you add an option to an existing effect (§4) or a new helper with logic.
- GPU ports cannot be tested on the JVM. Verify on a device/emulator (API 33+): the self check log,
  then add the effect in the editor and compare it with Settings → "Tried effects on the CPU" (the
  held effect in the add menu is drawn on the CPU) or with the desktop build.

---

## 8. Checklist

- [ ] `EffectType` entry appended (no renames/removals); spec registered via `fx(...)` with label, group, description.
- [ ] Standard param keys; sensible defaults; sizes scale with `u`/`rad`/`bounds`.
- [ ] Loops seamlessly (integer repeats of `t`); deterministic (seeded hashes only).
- [ ] Per-frame work in the maker, no allocation per pixel; `null`/`false` when it does nothing.
- [ ] Menu category / screen space set if the default is wrong.
- [ ] GPU port (if any) uses the same per-frame values as the CPU, follows the AGSL rules, and is in
      a registry that `selfCheck` covers.
- [ ] `testDebugUnitTest` passes and the contact sheet shows the effect looking right.
- [ ] `IDEAS-effects.md` updated if the effect was on the ideas list.

## 9. Style of the codebase

- KDoc on every non-obvious function, in plain English, saying *what* and *why* (see the existing files).
- Short local names in kernels are normal here (`k`, `q`, `sc`); keep them consistent with neighbours.
- User-facing text: short, plain, sentence case, no jargon ("Strength", "Waves", "Soft edge").
- Keep files under ~1000 lines; start a new `GenFxXxx.kt` / port file rather than growing a big one.
