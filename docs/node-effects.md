# Node effect: design

> For a current map of the code (stacks, Matrix, Motion stack, sides, preview circle, how to add
> a node or an op), start with [node-system.md](node-system.md). This file is the original design.

A custom effect (`ModType.NODE_FX`, "Node effect") whose look is a graph of nodes, modelled on
Blender's shader and compositor nodes. This file has the three design steps: the node list (1),
the requirements of the editor UI (2), and how a graph is processed on the GPU and the CPU (3). The
code is in `anim/NodeIr.kt`, `NodeLib*.kt`, `NodeCompiler.kt`, `NodeCpu.kt`, `NodeAgsl.kt`,
`NodeGpu.kt`, `NodeFx.kt`, the data in `data/NodeGraph.kt`, the editor in `ui/editor/NodeEditor*.kt`.

---

## 1. Nodes

### 1.1 Sockets

| Type | Colour | Value | Blender |
|---|---|---|---|
| Float | grey | one number | Float |
| Vector | violet | x, y, z | Vector |
| Color | yellow | r, g, b, a, straight, sRGB 0..1 | Color |
| Image | teal | a picture that can be read anywhere (a texture) | Image (compositor) |

Float, Vector and Color are **fields**: a value at every pixel, like Blender's shader nodes. Image is
a **texture**, like the compositor's images. Links convert as Blender does:

| from → to | conversion |
|---|---|
| Float → Vector / Color | (f, f, f) / (f, f, f, 1) |
| Vector → Float | (x + y + z) / 3 |
| Color → Float | luminance (0.299, 0.587, 0.114) |
| Color ↔ Vector | rgb ↔ xyz (alpha 1) |
| Image → field | the image read at this pixel (*implicit sample*) |
| field → Image | the field rendered to a texture first (*implicit bake*, see 3.3) |

An input with no link uses its own value (stored with the effect) or an *implicit* value: texture
nodes take the Object coordinates, Gradient and Sample image take UV, Image inputs take the element.

Coordinates are 2D, y down (screen); z is 0. **UV**: 0..1 over the element's box. **Object**:
centred on the effect's anchor, 1 = the element's size. **Frame**: 0..1 over the frame. Sizes are
in element units, so a graph looks the same at preview, editor and export size.

### 1.2 The list (52 nodes, the first version)

The app has 114 by now: see the [node list](guide/10-node-list.md).

| Category | Node | Inputs → outputs | Blender counterpart |
|---|---|---|---|
| **Input** | Element | → Image, Color, Alpha | Render Layers / Image |
| | Picture | (element of the scene) → Image, Color, Alpha | Image (input texture) |
| | Depth output | Depth, Mask → Image (into the depth picture) | |
| | Depth | Near at, Far at, Focus, Sharp range → Depth (0 near .. 1 far), Out of focus, Image | Z pass |
| | Texture coordinate | → UV, Object, Frame | Texture Coordinate |
| | Time | → Time (0..1 over the loop) | Scene Time |
| | Loop wave | Cycles, Phase, Min, Max (shape: sine, triangle, saw, square, pulse) → Value | (driver) |
| | Value | → Value | Value |
| | RGB | → Color | RGB |
| | Element info | → Random, Aspect, Center | Object Info |
| **Special** | Grab pass | Image (stored under a name) → Image | (Unity: GrabPass) |
| | Grab texture | (name; place: in the frame / fit element / fit, held still) → Image, Color, Alpha | (Unity: _GrabTexture) |
| **Texture** | Noise texture | Vector, Scale, Roughness, Lacunarity, Distortion (Detail, Loops) → Fac, Color | Noise Texture |
| | Voronoi texture | Vector, Scale, Randomness (feature: F1, F2, edge, cells) → Distance, Color, Cell | Voronoi Texture |
| | Wave texture | Vector, Scale, Distortion, Detail scale, Phase (bands/rings, X/Y/diagonal, sine/saw/triangle) → Fac, Color | Wave Texture |
| | Gradient texture | Vector (linear, quadratic, easing, diagonal, spherical, quadratic sphere, radial) → Fac, Color | Gradient Texture |
| | Checker texture | Vector, Color 1, Color 2, Scale → Color, Fac | Checker Texture |
| | Brick texture | Vector, Color 1, Color 2, Mortar, Scale, Mortar size, Offset, Row height → Color, Fac | Brick Texture |
| | Magic texture | Vector, Scale, Distortion (Depth) → Color, Fac | Magic Texture |
| | White noise | Vector, Seed → Value, Color | White Noise Texture |
| | Perlin noise | Vector, Scale, Roughness, Lacunarity, Seed (soft, turbulence, ridges; Detail, Loops) → Fac, Color, Vector, Slope | Noise Texture (types) |
| | Curl noise | Vector, Scale, Strength, Roughness, Seed (Detail, Loops) → Flow, Moved vector, Speed, Angle, Fac | |
| | Cell noise | Vector, Scale, Randomness, Crack width, Roughness, Seed (bubbles, cracks, crystals, mosaic; Detail) → Fac, Color, To center, Cell | Voronoi Texture |
| | Marble texture | Vector, Scale, Warp, Veins, Color 1/2, Seed (marble, clouds, silk; Detail, Loops) → Color, Fac, Warp vector | |
| | Block noise | Vector, Scale, Block width, Fade, Seed (Changes per loop) → Value, Color, Vector, Block UV, Block | White Noise Texture |
| | Glitch lines | Vector, Lines, Density, Shift, Seed (across/down; Changes per loop) → Fac, Random, Shift, Moved vector | |
| | Scatter | Vector, Scale, Size, Size random, Randomness, Density, Softness, Seed (dot, ring, sparkle, glow; Twinkles) → Fac, Color, Random, Shape UV, Position | |
| | Wood texture | Vector, Rings, Distortion, Grain, Color 1/2, Seed (boards, rings) → Color, Fac, Grain, Ring | |
| | Caustics | Vector, Scale, Sharpness, Light, Water, Seed (Detail, Loops) → Color, Fac, Ripple | |
| | Ripples | Vector, Waves, Spread, Fade out, Seed (Sources, Loops) → Fac, Height, Slope, Color | |
| | Hexagons, Triangles, Truchet tiles, Dot grid, Fish scales | Vector, Scale, … → Color, Fac, a distance, Random, Tile UV, Tile | |
| | Weave | Vector, Scale, Band width, Shading, colors (plain, twill, basket) → Color, Height, Across, Fac, Strand UV | |
| | Stripes | Vector, Scale, Width, Angle, Bend, Softness (straight, zigzag, waves, steps; Loops) → Color, Fac, Across, Stripe UV | |
| | Spiral, Rays | Vector, Turns/Twist, Width, Softness (Arms/Rays, Loops) → Color, Fac, Across, Angle/Distance, Spiral UV/Mirrored vector | |
| | Shape | Vector, Size, Roundness, … (circle, polygon, star, heart, cross; filled, outline) → Fac, Color, Distance, Direction, Shape UV | |
| **More** | Color key, RGB curves, Color balance, Replace color, Dither | colors in → Color (and Matte / Pattern) | Keying, RGB Curves, Color Balance |
| | Glare / bloom, Directional blur (direction, zoom, spin), Lens distortion, Relief light, Median / Kuwahara | Image (or Height) → Color, … | Glare, Directional Blur, Lens Distortion, Normal + light, Kuwahara |
| | Vector math: Refract, Faceforward | | Vector Math |
| | Sample image | Image, Vector (closest/linear; clip, extend, repeat, mirror) → Color, Alpha | Image Texture |
| **Color** | Mix color | Factor, A, B (19 blend modes, use alpha, clamp) → Result | Mix (Color) |
| | Alpha over | Factor, Background, Foreground → Color | Alpha Over |
| | Set alpha | Color, Alpha (replace / multiply) → Color | Set Alpha |
| | Hue / saturation / value | Hue, Saturation, Value, Factor, Color → Color | Hue/Saturation/Value |
| | Bright / contrast | Color, Bright, Contrast → Color | Brightness/Contrast |
| | Gamma | Color, Gamma → Color | Gamma |
| | Invert | Factor, Color → Color | Invert Color |
| | RGB to BW | Color → Value | RGB to BW |
| | Posterize | Color, Steps → Color | Posterize |
| | Color ramp | Factor (2..8 stops; linear, constant, ease) → Color, Alpha | Color Ramp |
| **Converter** | Math | A, B, C (41 operations, clamp) → Value | Math |
| | Vector math | A, B, Scale (25 operations) → Vector, Value | Vector Math |
| | Map range | Value, From min/max, To min/max, Steps (linear, stepped, smooth, smoother; clamp) → Result | Map Range |
| | Clamp | Value, Min, Max (min-max / range) → Result | Clamp |
| | Mix value | Factor, A, B (clamp) → Result | Mix (Float) |
| | Mix vector | Factor, A, B → Result | Mix (Vector) |
| | Separate color | Color (RGB / HSV) → R, G, B, A | Separate Color |
| | Combine color | R, G, B, A (RGB / HSV) → Color | Combine Color |
| | Separate XYZ | Vector → X, Y, Z | Separate XYZ |
| | Combine XYZ | X, Y, Z → Vector | Combine XYZ |
| **Vector** | Mapping | Vector, Location, Rotation, Scale (point, texture, vector) → Vector | Mapping |
| | Vector rotate | Vector, Center, Angle (invert) → Vector | Vector Rotate |
| | Polar | Vector, Center (to polar / from polar) → Vector | (compositor Polar) |
| | Kaleidoscope | Vector, Center, Rotation (Segments) → Vector | — |
| | Tile | Vector, Count X, Count Y (mirror) → Vector, Cell | — |
| | Twirl | Vector, Center, Angle, Radius → Vector | (compositor Twist) |
| **Filter** | Blur | Image, Size, X, Y → Image | Blur |
| | Bake | Color → Image | (implicit in the compositor) |
| | Filter | Image, Distance, Factor (sobel, laplace, sharpen, emboss, soften) → Color | Filter |
| | Pixelate | Image, Size → Color | Pixelate |
| | Dilate / erode | Image, Distance (dilate / erode) → Alpha, Color | Dilate/Erode |
| | Effect stack | Image (its own list of the app's effects) → Image | (none: a group of effects) |
| **Output** | Output | Color, Alpha → the effect's result | Composite |
| | Preview | any → shown alone (tap an output's socket) | Viewer |
| **Layout** | Reroute | any → same | Reroute |

Math operations: add, subtract, multiply, divide, multiply add, power, logarithm, square root,
inverse square root, absolute, exponent, minimum, maximum, less than, greater than, sign, compare,
smooth minimum, smooth maximum, round, floor, ceil, truncate, fraction, truncated modulo, floored
modulo, wrap, snap, ping-pong, sine, cosine, tangent, arcsine, arccosine, arctangent, arctan2,
sinh, cosh, tanh, to radians, to degrees. Vector math: add, subtract, multiply, divide, multiply
add, cross, project, reflect, dot, distance, length, scale, normalize, absolute, minimum, maximum,
floor, ceil, fraction, modulo, wrap, snap, sine, cosine, tangent. Blend modes: mix, darken,
multiply, burn, lighten, screen, dodge, add, overlay, soft light, linear light, difference,
exclusion, subtract, divide, hue, saturation, color, value.

Differences from Blender, on purpose: everything is 2D on a picture (no shaders, normals, lights,
geometry); y points down; colours are sRGB like the rest of the app; there are no node groups yet;
animation is seamless by construction (Time is 0..1 over the loop, Loop wave and the Noise
texture's Loops count whole cycles); Detail and the Color ramp's stop count are settings that
change the program (not socket values).

### 1.3 Node settings

A node has **sockets** (linkable values) and **settings** (choices like the Math operation or the
blend mode, and whole numbers like Detail). Socket values are uniforms on the GPU: changing or
animating them never rebuilds a shader. Settings change the program; a new program is built once
and kept.

---

## 2. Editor UI requirements

**Where**: the effect's settings show "Edit nodes" (and a short summary of the graph). It opens a
panel (an overlay inside the editor, under the property popup and colour picker so those still open on top of it) over the bottom ~60 % of the screen; the live preview stays visible above it, so every
change is seen at once. Back / the close button leaves it.

**Canvas**
- R1 Pan with one finger on empty space, pinch to zoom (0.35×..2×) around the fingers; a dot grid
  moves with it. "Fit" frames all nodes.
- R2 Nodes are cards: header in the category colour with the title, a collapse arrow; settings
  (choice chips) under the header; outputs on the right, inputs on the left, one row each.
- R3 An unlinked input shows its value inline: a number field (drag sideways to scrub, finer when
  zoomed in; tap to type), a colour swatch (tap: the app's colour picker), x / y / z fields for
  vectors. Linked inputs show only their name. Image inputs show "Element" when unlinked.
- R3a Number fields look like the Effects tab's sliders: the track shows what the value drives
  (`nodeTrack`: a hue gradient for Hue, saturation, contrast, exposure for Bright / Gamma /
  Value, the alpha checker for Factor / Alpha, red / green / blue ramps for the channels…) and is
  tinted by its kind (`sliderKindOf`); a bounded value fills from its neutral point to the value
  with a handle bar, an open one shows the track faintly. Drag to scrub, **double tap to reset**,
  **hold to type a number** (the keyboard opens at once; the Effects sliders do the same when their
  value is held).
- R4 Tap the value on the right of a number field (as on the Effects sliders), or hold a colour
  swatch: the app's property popup (links, curves, input field, and **⇱ In effect**, see
  R14a). Socket values are stored as the effect's values, and `NodeValues` gives their property
  paths a default, range, slider track and name ("Noise texture: Scale"), so input fields, links and
  the popup treat them like any other effect setting.

**Linking**
- R5 Drag from an output socket: a wire follows the finger; dropping it on (or near: 28 dp) an input
  links them. Dropping it on empty space opens the add menu at that point and links the new node's
  first input of a matching type (Blender's link-drag search).
- R6 Dragging from a linked input picks up its wire (Blender), to move it to another input or drop
  it on nothing to delete it.
- R7 One link per input; a new one replaces the old. Links that would make a loop are refused.
- R8 Wires are curves in the colour of their output type; a wire into a socket of another type
  shows both colours (it converts); wires into errors are red.

**Nodes**
- R9 Drag a header to move a node. Tap selects; the selected node has an outline.
- R10 Toolbar: Add, Duplicate, Delete, Mute (passes its first input through, like Blender's M),
  Preview (show this node's first output as the result, like the Viewer; tap again to leave),
  Fit, Close. The Output node cannot be deleted.
- R10a Tap an output's socket: the **Preview** node (one per graph, made when needed) moves next
  to that output, is linked from it and is shown (`NodeGraph.view`); the socket gets a white ring.
  Tap it again, or the Preview node's eye, to go back to the Output. A previewed number, vector or
  colour without an alpha of its own (the same alpha everywhere) takes the element's alpha, the
  Output's default, so it shows in the element's shape instead of filling its box.
- R11 Add menu: categories as in 1.2, a search field, a short description per node, and an icon
  per node on a badge in its own colour (`NodeIcons.kt`).
- R12 Errors (a loop, a per-pixel value in a setting that must be the same everywhere, a missing
  picture) are shown on the node in red and in a bar; the effect still draws (that input uses its
  own value).

**Data and undo**
- R13 Every change goes through the effect (`VisualMod`): live while dragging, one undo step when
  the gesture ends. Node positions are part of the graph, so moving nodes is undoable too.
- R14 Copy / paste / prefabs of the effect carry the graph (it is part of `VisualMod`).
- R14a Exposed values: the pin of a selected node picks which of its unlinked values also show
  in the Effects tab, under Edit nodes, as ordinary sliders / colour rows (`NodeGraph.exposed`,
  value keys; a vector by its parts). They are the same effect values, so animating and linking
  work there too. Exposed inputs carry a dot on the node. The property popup of a node value has the
  same switch (⇱ In effect), next to ✎ Input. Exposed sliders use the node value's track (R3a).
- R14b Node effects are a prefab kind (Prefabs › Node effects): built-ins from
  `NodeDefaults.presets`, own ones saved from the editor's Save button or the library's Save.
  Using one adds the effect to the selected element (nothing selected: an FX Bundle).
- R14c The preview of a node (the eye) shows that node's result alone: the element solo, its
  effects up to the Node effect, none after it.
- R14d Nodes move by their header only; the colour ramp opens the Gradient effect's stop editor
  (stops kept by index; the ramp node sorts them, in the uniform pass when they are fixed).

**Performance**
- R15 The editor never renders: the preview renders the effect. A slider change only changes
  uniforms (no shader rebuild); a structural change (link, setting) rebuilds once.

**Effect stack node**
- R16 The Effect stack node runs a list of the app's ordinary effects (Glow, Outline, Pixelate,
  even another Node effect) on the image coming in, in order, exactly as an element's effects run
  on its layer, and gives the result as an Image. Each effect keeps its own values, blend, opacity,
  speed curve and offset; with none (or all off) the image passes as it is. Muted: it passes too.
- R16a Done (pipeline, §3.7): the node (`NodeLib.EFFECTS`, id `effects`), its list
  (`GNode.mods`, saved with the graph), the stage, both renderers, nesting, the room around the
  element. Not in the Add node menu yet: it waits for the editor below.
- R16b The editor (done, `ui/editor/NodeStackCard.kt`):
  - The node is drawn as the Effects tab's list, not as the other nodes' design: a wider card
    (264 dp) with the image output and input rows under the header (their sockets on the sides),
    then one card per effect, the top one applied last as in the Effects tab. Each has a fold arrow,
    its name (struck through when off), the blend (tap: next), a "⋮" menu (up, down, all blends,
    duplicate, delete) and its on / off switch. Unfolded: its settings, its colors and Opacity.
  - "Add effect" opens the effect menu (tabs, search, tiles). Node effects and Bones are refused.
  - Edits go through `NodeGraph.withNodeMods`. The card's height is measured (`NodeStack`), so
    boxes, lasso and fit match it.
  - Property paths: the inner effects use the usual `e/<el>/x/<inner mod>/<key>` (and `xc`) paths.
    `Element.mod` / `updateMod` also find effects inside Effect stack nodes (`VisualMod.inner` /
    `updateInner`), since effect ids are unique. So input fields, links, the property
    popup and the color picker work on them without new path kinds.
  - Copied / pasted / duplicated stacks get new effect ids (`NodeStack.fresh`).
  - Not in the node card yet: the gradient stops, curves and text editors (those effects keep
    what they were made with; they can't be edited there).
- R16c Limits, on purpose: effects that draw the element again at another time (Trail,
  Afterimage, Motion blur through `ModContext.drawBase`) draw the bare element, not the node's
  image; points carried by an element's warps (`FrameRenderer.stick`: anchors, stuck elements) do
  not follow warps inside the node; screen space effects run in the element's space here.

---

## 3. Processing: the render pipeline

```
NodeGraph + settings ──compile──▶ IR (scalar SSA DAG) ──partition──▶ Plan
                                     │                                  │
                                     │          per frame               ▼
                     values ──▶ uniform pass (CPU, once) ──▶ U[]  ──▶ stages ──▶ result
                                                                      GPU: one AGSL shader per field stage
                                                                      CPU: tile VM per field stage
```

### 3.1 Compile: graph → IR

The compiler walks back from the Output node (or the previewed node), so nodes that do not reach
the output cost nothing. Each node's definition builds its outputs from a small set of scalar
operations (`NodeIr`): arithmetic, `floor`/`fract`/`mod`, trigonometry, comparisons, `select`,
and a few library calls (`hash`, `vnoise`, `voronoi`, `rgb2hsv`, `hsv2rgb`, `sample`). The same
definition serves the CPU and the GPU, so both run the same formulas (the guide's requirement 4)
from one source. A vector is three scalars, a colour four.

The builder hash-conses every operation (common subexpressions are shared) and folds constants.
Every value is marked **varying** (it depends on the pixel: x, y or a texture read) or **uniform**
(it depends only on settings, values and time).

### 3.2 Hoisting

All uniform values are computed once per frame on the CPU (a scalar pass over the IR) and handed to
the shaders as one uniform array `U[]`. This is what keeps per-frame work out of the shaders
automatically (the guide's "move per-frame constants into Kotlin"), and it is why changing or
animating a value never builds a new shader: only structure (links, settings) is in the shader
source, so a source can be cached by its text (`ShaderPool`, `GpuPorts.make`).

### 3.3 Stages: where the graph is cut

A pixel field is evaluated at the pixel being drawn. Most nodes only need that, so a whole graph
of them is **one fused shader**. Only two things need a texture first:

1. **Blur** needs its input everywhere at once: on the GPU it is the platform's Gaussian blur
   (`RenderEffect`), which needs a picture.
2. A **field turned into an Image** (an explicit Bake, or a field linked into an Image input):
   reading it at other places (Sample image, Filter, Pixelate, Dilate) would otherwise mean
   evaluating the whole upstream graph again for every tap.

These are the only barriers. The compiler makes a *stage* for each: a **field stage** (one shader:
its outputs and every varying value they need, stopping at texture reads) or a **blur stage**.
Uniform values shared by stages are computed once; varying values used by two stages are computed
in each (cheaper than another texture). An Output that only shows a texture (Blur → Output) needs
no last shader: the texture is drawn as it is.

### 3.4 GPU dispatch

Every stage is recorded into the frame's display list as a `RenderNode` with a `RenderEffect`, so
the whole graph is drawn by the GPU in the frame's single pass: no read-back, no waiting.

- A field stage's shader reads its textures from one input (`RenderEffect` binds a single one):
  with one texture it is that texture's node; with several they are drawn side by side into an
  **atlas** node (the trick `GpuDistance` uses) and the shader reads cell *k* at an offset. Pictures
  of other elements are bound as their own `BitmapShader` inputs.
- Each read clamps to its cell, so linear filtering never bleeds between cells; clip / extend /
  repeat / mirror are done in the shader.
- A shader that the driver will not compile (logged under `GpuPorts`) runs that stage on the CPU
  (read back once), so the effect never disappears.

### 3.5 CPU reference

The same plan runs on the CPU (the desktop build, previews, and the CPU renderer): a field stage is
a tiny VM over tiles of 1024 pixels, one `FloatArray` per live scalar (registers are reused once a
value is no longer needed), each IR operation a tight loop over the tile. Blur stages use the
renderer's own blur. Textures are 8-bit, as on the GPU.

### 3.6 Caching

Plans are cached by graph structure plus settings (an LRU of 128); shaders by source text. A frame
costs: the uniform pass (microseconds), one `setFloatUniform` per stage, and the GPU's work.

### 3.7 Effect stack stages

An Effect stack node is a third kind of barrier: a **stack stage** (`NodeStage.Stack`: source
image, result image, node id). Its effects are not compiled in. They are read from the node when
the frame is drawn (`NodeEnv.stack`), and the plan's cache key leaves them out, so changing or
animating an inner effect never rebuilds the plan or a shader.

- Run by the renderer itself: `Effects.applyNested(mods, ctx.withLayer(image))` is the same
  `Effects.apply` an element's effects go through, so every effect works there, on the GPU as on
  the CPU, with nothing to port.
- Nesting: the renderer is drawing the Node effect's own result while the stack runs, so the stack
  runs on a **child renderer** (`Effects.makeChild`: a `GpuEffects` on the same node pool, or a
  `ModRenderer`), made once per level and kept. Its own result surface is untouched by the
  outer one. Levels stop at `Effects.MAX_NEST` (3, the element's own effects included); deeper,
  the image passes.
- CPU: the image is copied into a new bitmap first (the CPU renderer changes its layer in place);
  a picture is laid over the element's box first, as for blurs. GPU: the stage's input is a node of
  the frame and the stack's result is too; nothing is read back.
- Room: `EffectReach` counts a Node effect's farthest stack, and the copies check
  (`EffectReach.deep`) sees copy effects inside it, so glows and afterimages inside a node get the
  same room around the frame as outside.

## Depth

The **Depth** node reads a depth picture (`ImgSrc.Depth`, `DepthPicture`), sampled at the pixel; its
*Image* output can be sampled elsewhere, blurred or sent through an Effect stack. *Of*:

- **Scene** (default): how far away what is seen at this pixel is. On the camera it is the picture the
  depth effects use (drawn along with the scene while a camera effect wants it, `DepthFx.wanted`). On
  an element the scene is drawn once more for it (`FrameRenderer.elementDepth`), so it costs about a
  scene per element that reads it. The element itself counts with its plain
  shape, without its effects. Depth nodes of others met while that happens read the round one.
- **Layers below**: only what lies below the element.
- **Element, as if round**: the element alone (what the depth effects on an element use).

The **Depth output** node (`anim/DepthOut.kt`) draws into the depth picture without drawing pixels:
*Depth* where its *Mask* is (not linked: the element's shape), over the element's own depth, or added
to it (0.5 = no change). It is only worked out when something reads the depth picture, and is drawn in
the order of the layers: elements above cover it.

## Grab passes

A **Grab pass** node stores the image linked into it under a name ("Grab 1"); **Grab texture** nodes
of that name give it back anywhere in the scene: a later effect of the same element, another
element, or the camera's effects (`data/Grabs.kt`, `anim/GrabPass.kt`).

- An element drawn before its picture is read (always so for the camera) hands over a copy as its
  effect runs; nothing is drawn twice. Else (drawn later, hidden, or its layer kept from an earlier
  frame) the picture is drawn when it is read: the element with its effects up to the Grab pass, kept
  in the preview's layer cache. So the order does not matter.
- On the GPU the copy is the element's own render node. Drawing nodes on their own (a read back, a
  kept layer) empties them (`GpuFx.drawn`): a frame where that happened after a copy was read is
  recorded again without copies.
- *In the frame*: the image lies where its element is; for the camera, where the camera shows it.
  An element that reads it gets it so that it is seen where the camera shows the source, also when the
  two are at different depths. *Fit element*: the box the source has at rest (no motions, no curves)
  stretched over the reader's box, so its motion is seen in it; *Fit, held still*: the box it has now.
- **Picture of** on the Grab pass: *This frame*, *Last frame* (*Frames apart*: how many frames ago) or
  *All previous frames* of the loop over each other (every how manieth; *Older ones fade*). Earlier
  frames are drawn anew (`GrabScope.grabPast`), not remembered: every frame can be drawn on its own
  and the loop has no seam. An effect that reads its own last frame echoes up to 8 frames (with the
  layers below, or on the camera: 3). All previous frames: at most 120 pictures (24 of whole scenes),
  spread over a longer loop; this costs one drawing of the element (or scene) each.
- **From** on the Grab pass: *Its image* (what is linked in), or the picture as it was before the Node effect the
  node is in: *Element before* (the element with the effects above this one) or *All drawn before* (the layers below
  with the element over them, the element's opacity and blend mode left out). The node's own image output gives it too,
  so no Grab texture is needed in the same graph. The layers are read as `Grabs.BEFORE` (`GrabScope.sceneBefore`): the
  scene as it was drawn up to the element, copied or drawn again as for *With layers below*. On the camera both are its picture.
- **Take** on the Grab pass (not with *All drawn before*): *Element only*, or *With layers below*: its image (with the element's
  blend mode and opacity) over everything drawn below the element, as one picture of the whole frame
  (so *Fit element* fits the frame). An element below it that reads it is left out of its own copy.
  The scene is copied at that point while it is drawn (`drawScene`: `cuts`), or drawn again up to the
  element for a reader that comes earlier.
- A copied element reads its own grab pass first, else the first of that name in the scene.
- An element cannot read a grab pass of the camera (the camera films the elements), and a grab that
  reads itself is empty.
- What a layer reads is part of its cache key (`FrameRenderer.grabKeys`).
- The **Grab pass** effect (`ModType.GRAB_PASS`) does the same without nodes: *Set* stores the picture
  up to it, *Get* shows a stored one, under the same names as the nodes. `Grabs.nodes` turns it into
  the graph that does it; its name is in `VisualMod.text`. It cannot go in an Effect stack node.
- Grab passes inside an Effect stack node are not found; Grab textures there work.

## Reading past the frame

Lenses, zooms and shakes read the picture past the frame. `anim/SampleReach.kt` works out how far:
a warp kernel is asked where each pixel reads from, a pass kernel is run on a small blank layer while
its `sample` calls are noted (`FISHEYE`, `TWIRL`, `RIPPLE`, `WAVE`, `RGB_SPLIT` and `KALEIDOSCOPE`
by hand). The need goes down the stack: each effect gets a view that far past the frame
(`ModContext.seeing`), layers get the room, screen effects run on a wider screen, and camera effects
on a renderer with room around the frame (`FrameRenderer.forCamera`). At most half a frame on each
side; transitions are left out.

## Buffers (pictures kept between frames)

**Buffer write** keeps the image it gets under a name; **Buffer read** gives it in the next frame
(`anim/Buffers.kt`). Read, fade, write again = trails and spreading paint. Frames before
the first one are run from empty buffers, then the loop is shown. **Run**: *Limited* (the default)
runs only the last **History** frames, *Whole loop* all of them, so frame 0 starts with what the end
of the loop left, for what builds up or fades slowly. The editor starts at the frame on screen and
shows each one as soon as it is final. The passes only draw the elements that write (the whole
scene for a write on the camera), on the CPU, and are kept per document and size. The editor's live
preview does not wait for them: until they are done, each frame reads what the one before it wrote.
Memory: one frame-sized picture per buffer and frame.

**Trail** is that loop in one node; it keeps a buffer of its own per element.
Limited caps Keep so that the oldest of the History frames has faded to 2%. With plain values, no
Blur and no other buffers or grab passes in the scene it is put together from a stack of the images
it gets (`anim/TrailStack.kt`): changing Keep, Move, Grow or Turn draws none of them again.

## The element as data

**Element info** also gives where the element is now (Position, Rotation, Scale, Size, Opacity) and
its Index / Count among the scene's elements; **Element motion** gives how it moved over a window
(Move, Speed, Direction, Spin, Growth). Effects using these are drawn anew every frame.
**Displace** pushes an image by another one: its red / green, or its brightness slopes.

