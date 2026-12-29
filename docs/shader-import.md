# Importing Shadertoy / GLSL shaders

An imported shader is an effect (`EffectType.SHADER_FX`) that carries its own source. Add one with the
**`</>` button** in the Effects tab (next to "Add a node system"), or in a Node effect's
**Effects node** node (+ → "Import shader…"). Inside a stack its settings get the same driven-value
sockets as any other effect's, so a node graph can drive them.

Code: `data/ShaderDef.kt` (the data), `data/ShaderLibrary.kt` (shaders kept on the device),
`anim/ShadertoyTranslator.kt` (GLSL → AGSL), `anim/ShaderFx.kt` (the effect, its settings, drawing),
`ui/editor/ShaderImportDialog.kt`. Tests: `ShadertoyTranslatorTest` (translation + compile under Robolectric).

## What it takes

Paste a Shadertoy **Image** shader (`void mainImage(out vec4 fragColor, in vec2 fragCoord)`).

| Shadertoy | Here |
|---|---|
| `iResolution` | the layer's size |
| `iTime` | seconds into the loop: loop length × position (see "Loop type") |
| `iFrame`, `iTimeDelta`, `iDate` | derived from `iTime` (60 fps) |
| `iMouse` | zero, or the "Mouse X / Y" settings when "Use mouse" is on |
| `iChannel0` | the element's picture (straight color; y up as on Shadertoy) |
| `iChannel1–3` | random noise (a warning says so) |
| `gl_FragCoord` | `fragCoord` |

Not supported (a message says which): buffers / multipass, `#include`, `do…while`, textures passed to
functions, sound, bit operations (the phone's compiler error is shown).

## Settings

1. **Annotated uniforms** — declare a `uniform` and put a comment after it:
   ```glsl
   uniform float uSpeed;  // @range 0 5 1 "Speed"       min max default label
   uniform int   uCount;  // @range 1 8 3 "Count"
   uniform bool  uFlip;   // @toggle on "Flip"
   uniform vec2  uCenter; // @range 0 1 0.5 0.5         two sliders (X, Y)
   uniform vec3  uTint;   // @color FF8040 "Tint"       a color (vec4: with alpha)
   uniform int   uMode;   // @choice "Soft|Hard" 0 "Mode"
   ```
   A plain `uniform float|int|bool|vec2|vec3|vec4` without a comment is exposed too (0..1, color white).
2. **Constants** — numeric `#define X 1.5` and `const float X = 1.5;` are listed in the dialog; tick the
   ones to turn into sliders (only decimals: whole numbers are often loop bounds or array sizes).

Always present: **Loop length**, **Loop type**, **Start time**, **Result**.

- *Loop type*: Cross-fade (default; the end of the loop blends into its start, so any shader loops
  seamlessly; costs two evaluations of the shader while blending), Ping-pong, Wrap (jumps unless the shader is periodic).
- *Result*: Replace (opaque, like Shadertoy), Keep element shape (the shader's color inside the
  element's alpha; the default when it reads `iChannel0`), Shader alpha over element.

## How the translation works / what AGSL lacks

Found by compiling probes (`RuntimeShader(src)` works under Robolectric): no `#define` / `#if`, no `while`,
no `uniform bool`, no `uint`, no `%`, no array constructors, no dynamic loop bounds or array indices, global
initializers must be constant, `round trunc tanh sinh cosh isnan fwidth dFdx` are missing (and a program cannot
define its own `round`). The translator therefore has its own preprocessor (object and function macros,
`#if/#ifdef/#else`), `while` → bounded `for`, `%` → inline arithmetic, array constructors → element
assignments, global initializers moved into the per-pixel call, `sh_`-prefixed replacements for the
missing functions, and renames words AGSL reserves (`input`, `sample`, `half`…).

A shader whose loops are bounded by something that is not a constant still fails on the phone: the dialog shows
the compiler's message and "Add" stays off.

## Things to know

- GPU only (like Node field stages): the CPU renderer leaves the effect out. No unit test draws it (Robolectric
  cannot draw a `RuntimeShader`); check a new shader on the phone.
- The project stores the GLSL in the effect (`Effect.shader`), so it opens anywhere; the AGSL is made when
  needed (`ShaderImport.compiled`, cached), so translator fixes reach old projects.
- `EffectType.SHADER_FX` is left out of the add menus (`FxCategories.byCat`, `EffectSpecs.byGroup`): it needs a shader.

## HLSL

Switch the dialog's **Language** to HLSL (it also switches itself when you paste HLSL). `anim/HlslTranslator.kt`
turns the HLSL into the Shadertoy-style GLSL above first, so everything else (settings, loop, result) is the same.

**Pixel shader**: the function that returns `SV_Target` (any name; `main` is renamed). Its inputs are made from their
semantics: `SV_Position` = the pixel (y down), `TEXCOORD0` = uv (0..1, origin top left), `COLOR` = white, others 0.
Plain parameters, a struct, or an `out` parameter with `SV_Target` all work.

| HLSL | Here |
|---|---|
| `cbuffer` members, plain globals | uniforms (settings; the `// @range …` comments work on them) |
| `time`, `Time`, `gTime`, `u_time`… (float) | `iTime`; `resolution`, `screenSize`… (float2) = `iResolution.xy` |
| `Texture2D` + `t.Sample(s, uv)` / `SampleLevel` / `Load`, `tex2D` | `iChannel0..3` (by `register(tN)`, else in order; the first is the element's picture) |
| `lerp frac saturate rsqrt atan2 ddx ddy mad mul fmod log10 sincos clip discard` | translated |
| `(float3)x` casts, `[unroll]`, `: register(..)`, `static const`, `1.0f`, `half` | translated / dropped |
| `float2x2(a, b, c, d)` | rows turned into AGSL's column order (scalar arguments only) |

Whole numbers in float statements become floats (`2` → `2.0`) unless the statement touches an `int` variable, a loop
header or an index; if the phone says "int to float", write `2.0`. Not translated (a message says which): compute /
geometry / hull stages, 3D and cube textures, buffers, bit intrinsics, `._11` member access, `GetDimensions`.

**Vertex shader** (a function returning `SV_Position`, with or without a pixel shader): AGSL has no vertex stage, so it
runs as a *mesh warp*. One quad covers the layer; the vertex shader's input position is the quad's corner in clip space
(-1..1, y up), `TEXCOORD0` its uv (top left origin). For every pixel the generated code finds the point of the quad the
vertex shader moves there (8 Newton steps on the vertex function, with a numeric Jacobian), then runs the pixel shader
with the vertex outputs *at that point* (matched by semantic). Right for waves, wobbles, bulges, scaling, turning; pixels
the moved quad does not cover are transparent. Not there: depth / z-buffer, several triangles or meshes, instancing,
`SV_VertexID`. A vertex shader alone draws the element through it. Cost: ~27 vertex-function evaluations per pixel.

## The Shader node

A shader as a node (`anim/ShaderNode.kt`, `EffectType.NODE_FX` graphs): add **Shader** (Filter category); it starts with a
small working shader. Tap its first row to open the code editor (GLSL or HLSL), **Use** applies it.

- **Inputs**: `iChannel0..3` are image sockets. Channel 0 unlinked = the element's picture. Channels 1–3 unlinked = noise,
  as in the effect. Every uniform is a socket (numbers, whole numbers, `vec2` as two numbers, colors); a toggle or choice
  is a setting on the card. Plus **Loop length** and **Start time**, and the settings **Loop type** and **Result**.
- **Outputs**: **Image** (a stage of its own) and **Color** (that image at this pixel).
- Socket values are uniforms: a wire into one must not change per pixel (a message says so; use the image inputs for
  per-pixel data).
- **GPU only**: on the CPU renderer (and for a shader the phone refuses) the node passes its first picture on. The pictures
  go into one atlas (as a field stage's), read by `shCh0_`…`shCh3_` (`NodeAgsl`'s clamped cells); one extra pass per node.
- Code: `NodeStage.Shader` (`NodeCompiler.kt`), `NodeGpu.shader`, `ShadertoyTranslator.translate(…, node = true)`
  (atlas prelude / readers), `NodeLib.of` (the per-node definition, like Math stacks). Tests: `ShaderNodeTest`,
  `HlslTranslatorTest`.

## Code function nodes

A **Code function** node (`anim/CodeFn.kt`, Filter category) is one function in GLSL or HLSL. The *last* function of its code
is the node; the ones above it are helpers (structs and constants too). Tap its first row to edit the code.

```glsl
// @in amount 0 1 0.5 "Amount"          min max default "Label"
// @in tint color FF8040 "Tint"         a color input
vec4 tintColor(vec4 color, float amount, vec4 tint) { return vec4(mix(color.rgb, tint.rgb, amount), color.a); }
```

- **Inputs** are the parameters: `float`, `int`, `bool` = number; `float2` / `float3` = vector; `float4` = color. A `float2`
  called `uv` is the pixel's place (0..1 over the layer, y up) and gets no socket; a `float4` called `color` (also `col`, `src`,
  `base`, `image`, `input`, `tex`) starts as the element's color. `out` / `inout` parameters and textures are not allowed.
- **Outputs**: **Result** (typed by the return type) and **Image**.
- **As a node on its own**: unlinked inputs are the node's values (sliders, colors), the result is a normal field.
- **Combined**: wire a code node's Result into another code node's input and they become **one generated shader**
  (functions renamed per node so names never clash, called in order, one pass). A node whose Result feeds two inputs runs once.
  Any other ordinary node can feed an input: a value that does not change per pixel is a uniform, a per-pixel one is rendered to a
  picture and read at the pixel (8 bits, 0..1; at most 4 of those per chain). Wires between code nodes keep full float precision.
  The chain's result leaving to an ordinary node (or the Output) is also 8 bits, clamped 0..1.
- **HLSL** works the same (lerp, saturate, … translated; no entry point, semantics, uniforms or textures needed).
- GPU only, like the Shader node. Tests: `CodeFnTest`.

