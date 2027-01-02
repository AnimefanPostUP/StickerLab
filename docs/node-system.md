# The Node system: how it works

An orientation to the Node effect (`EffectType.NODE_FX`): what the parts are, where they live, how a
graph becomes pixels, and how the editor is put together. Read this first when you change anything
node-related. The original design and the full list of the first nodes are in
[node-effects.md](node-effects.md) (§3 there goes deeper into the GPU dispatch). The editor's look
and sizes are in [stitch-node-editor.md](stitch-node-editor.md).

Paths below are relative to `core/src/main/java/com/subspace/stickerlab/` (`anim/`, `data/`, `gif/`) and `app/src/main/java/com/subspace/stickerlab/` (`ui/`).

---

## 1. The big picture

```
Effect (NODE_FX)
 ├─ graph: NodeGraph ── nodes (GNode), links (GLink), groups, view, exposed, wire style
 ├─ params: "node.key" → Float   (socket values, node settings, curve points)
 └─ colors: "node.key" → Int     (color socket values)
        │
        │  NodePlans.of(graph, mod)       cached by structure + settings (not positions)
        ▼
 NodeCompiler.compile ── NodeDef.build (per node) ──▶ Ir (scalar SSA, hash-consed, folded)
        │                                              + stages (Field / Blur / Stack)
        ▼
 NodePlan ── per frame: NodeEnv.inputs → uniformPass (CPU, once) → vals[]
        │
        ├─ GPU: NodeGpu.run   one AGSL shader per Field stage (NodeAgsl), RenderNodes, no read-back
        └─ CPU: NodeCpu.run   tile VM over the same IR (fallback, desktop, refused shaders)
```

Entry point: `Effects.drawNodeFx` in `anim/NodeFx.kt`. It is called like every other effect when
an element's effects are applied.

Key rule: **socket values are uniforms and settings are structure.** Dragging a slider or animating
a value never rebuilds a plan or a shader. Changing a link, a choice or a count (Detail, Math
operation, stack steps…) builds a new plan once, which is then cached.

---

## 2. Data model (`data/NodeGraph.kt`)

| Type | What it holds |
|---|---|
| `NodeGraph` | `nodes`, `links`, `groups`, `view` (the node shown instead of the Output: the Preview node), `exposed` (value keys shown in the Effects tab), `lineStyle`, `wireSlope`, `plainWires` |
| `GNode` | `id`, `type` (a `NodeDef.id`), `x`/`y`, `collapsed`, `muted`, `ref` (Picture's element, Jump name), `mods` (Effects node's effects), `group`, `ports` (legacy alt sockets), `ints`, `steps` (Math / Vector math stack), `sides` (which edges hold sockets), `motion` (Motions node's `MotionSettings`), `name` (the user's own title, shown instead of the kind's; set from the card menu's Name button), `drive` (Effects node's driven values, `"<effect id>~<value key>"`) |
| `GLink` | `from`/`out` → `to`/`input`, `lane` (the wire's upright x), `outBottom` / `inTop` (on the alternate edge sockets) |
| `GGroup` / `GPort` / `GRef` | packed groups: a card standing for its nodes, ports mapping to the inner sockets |
| `NodeSides` | the `sides` string "top,left,bottom" as `i`/`o`/`-`; the right edge always has the outputs |

**Values are not in the graph.** They are the effect's own `params`/`colors`, keyed
`NodeGraph.key(node, key)` = `"<node id>.<key>"` (a vector's parts are `.x`/`.y`/`.z`). So
links, curves, the property popup and input fields work on node values like on any effect setting.
`anim/NodeValues.kt` gives those keys their defaults, ranges, labels and slider looks. Node
settings (`Prop`s: choices, counts, toggles) are stored the same way, in `params`, as a number.

Everything is a `@Serializable` data class with defaults, so new fields stay back-compatible.
Older files keep working, for example: `ports = true` reads as sides `"iio"`, and a single-step
math node keeps its plain keys.

---

## 3. Node definitions (`anim/NodeLib*.kt` and friends)

A node type is a `NodeDef`: `id`, `label`, `cat` (`NodeCat`: Input, Texture, Color, Converter,
Vector, Filter, Output, Layout), `desc`, `ins`/`outs` (`Sock`: key, label, `ST` type, default,
range, `implicit`, `hidden`), `props` (`Prop`: choice / count / toggle), the optional `shown`
(which inputs show for these settings) and `outLabel`, and `build: NB.() -> Unit`.

Socket types (`ST`): `FLOAT`, `VECTOR`, `COLOR`, `IMAGE`, `MATRIX`, `ANY` (Reroute, Preview).
Wire colours are in `typeColor` (`ui/editor/NodeEditor.kt`).

`build` runs inside `NB` (the node builder, `anim/NodeLib.kt`). It reads inputs already converted
to the socket's type (`f("key")`, `v("key")`, `col("key")`, `img("key")`, `mat("key")`), settings
(`prop("key")`), builtins (`b(NodeBuiltin.X)`, `time`, `seed`), and declares outputs lazily:
`outF("k") { … }`, `out("k") { V }`. Only outputs that something reads are built. It emits IR
through `ir.*` (`add`, `mul`, `sin`, `floor`, `fract`, `hash`, `vnoise`, `op(Op.VORONOI …)`,
`proj`…). The same definition serves the GPU and the CPU, so there is one source of truth.

Where definitions live:

| File | Contents |
|---|---|
| `NodeLib.kt` | `NodeLib` registry (`def(type)`, `of(node)`, `all`), `NB`, `NodeDsl` (`fIn`, `vOut`, `choice`…), input, texture nodes |
| `NodeLib2.kt` | color, converter (Math, Vector math, Map range, Separate/Combine…), vector, filter nodes; `MATH_*`/`VMATH*` operation tables |
| `EffectDrives.kt` | Effects node driven values: the per-node definition with their sockets, `Override`s, `apply` (see §4) |
| `ExtraNodes.kt` | Vector, Random value, Switch, Compare, Boolean math, Exposure, Blackbody, Swizzle (and Color to vector, which it replaced: `NodeDef.old`, kept for graphs that have it), Repeat |
| `MotionNodes.kt` | Motions node (`motion_stack`: vector → vector + matrix), Transform matrix |
| `FloatCurve.kt` | Float curve (up to 8 points in hidden inputs `px0..7`/`py0..7`; linear or monotone cubic) |
| `MathStack.kt` | Math / Vector math as stacks of steps (`GNode.steps`) |
| `CodeFn.kt` | Code function node: one function as a node; chains of them compile into one `NodeStage.Shader` (see [shader-import.md](shader-import.md)) |
| `ShaderNode.kt` | Shader node: a GLSL / HLSL shader as a node, its uniforms as sockets (see [shader-import.md](shader-import.md)) |
| `DataNodes.kt` | Edge distance, Bone data, Particle system, Particle data (see §4a) |
| `WarpNodes.kt`, `WarpMap.kt` | Stretch & speed: how much the Bones effect (and its grid) moves, stretches and squeezes each place; the effects by it (`WarpFx`) (see §4a) |
| `SourceNodes.kt` | Source, Setting value: nodes that take another effect, layer, shape or setting by reference (see §4a) |
| `NodeData.kt` | the per-frame numbers of the data nodes (`InSrc.Data`) and the bone weight picture |

**Per-node definitions.** `NodeLib.def(type)` is the static definition. `NodeLib.of(node)` is the
one to use almost everywhere: for a Math / Vector math node with `steps` it returns a definition
built for that node (`MathStack.def`, cached by steps), whose sockets are per step (`b~id`,
`c~id`…). The first step keeps the plain keys, so old graphs read the same. For an Effects node
with `drive` it returns `EffectDrives.def`: the image input plus one factor socket per driven value
(`d~<fx>~<key>`), a hidden "to" input each (`t~<fx>~<key>`) and the Levels setting.

A **Shader node** with `GNode.shader` gets `ShaderNode.def(shader)`: image inputs `ch0..3`, one socket per uniform of the shader.

Special node types: `OUTPUT`, `VIEWER` (Preview), `REROUTE`, `JUMP_IN`/`JUMP_OUT` (wireless pair by
`ref`), `EFFECTS` (Effects node), `motion_stack`.

### Adding a node

1. Add a `NodeDef` to the right list (`ExtraNodes.defs` is the easy place). Give inputs sensible
   defaults and ranges, and use `implicit = Implicit.OBJECT/UV/ELEMENT_COLOR` where Blender would.
2. Build it from existing `ir` operations if you can; then the CPU and GPU agree automatically.
3. A new `Op` needs three implementations that must agree: `NodeMath` (constant folding,
   `anim/NodeIr.kt`), `NodeCpu.kt` (tile loop) and `NodeAgsl.kt` (shader source and helper
   function). Multi-result ops return 4 lanes and are read with `ir.proj(t, i)`. Example: `VORPOS`.
4. An icon and look go in `ui/editor/NodeIcons.kt` (otherwise it gets the default).
5. Add a unit test that evaluates it through `NodeCompiler` + `uniformPass` (see
   `test/.../anim/CurveMatrixTest.kt`). Check the GPU with BenchActivity's pixdiff on a phone,
   since no unit test compares the CPU and the GPU.

---

## 4. Compile: graph → IR → plan (`anim/NodeCompiler.kt`, `anim/NodeIr.kt`)

`NodePlans.of(g, m)` (`NodeFx.kt`) strips everything that does not change the program (positions,
groups, lanes, sides, `mods`, `motion`, view-only flags). It keys the cache on that shape plus every
setting's value (an LRU of 128), and compiles on a miss.

`NodeCompiler.Build`:

- Walks back from the Output, or from `g.view` (Preview: what is linked into it; any other node:
  its first output). Nodes that do not reach it cost nothing.
- `outputOf(node, out)` returns an `Out`: `Out.F` (a field `V` of a type), `Out.I` (an image index)
  or `Out.M` (a matrix: 6 IR values a, b, tx, c, d, ty).
- Reroute and Jump in pass through; Jump out finds its Jump in by `ref`. A muted node passes its
  first input of the output's type. Loops are found up front (`loopLinks`) and left out.
- `convert(out, toType)` does the implicit conversions: Float↔Vector/Color, Color→Float
  (luminance), Color↔Vector (rgb↔xyz, alpha↔w for vectors of 4 values), Matrix→Vector (its move), Image→field (an implicit sample
  at this pixel), field→Image (an implicit bake stage).
- **How many values a vector has** (`NodeWidths`) follows from the wires and the card's setting (`GNode.ints`, prefixes
  `v3:` / `v4:`; none = 2). A `V` always has four lanes, but W counts only at width 4; below that it is 1. Only the nodes
  in `NodeWidths.WIDE`, Combine XYZ and Swizzle carry a W. A width set to 2 only hides Z: a stored or default Z still counts.
  The editor asks `NodeWidths` for the Swizzle node's rows.
- The Output's **Depth shift** (`depth` socket, uniform) is compiled into `NodePlan.depth` (an IR value that is the
  same everywhere; -1 = none or per pixel). `nodeDepthShift` (NodeFx.kt) evaluates it without drawing (time, settings,
  motions only) for the element and its parents; `SceneEval.cameraViewFor` adds it to the element's depth, so it moves the
  element nearer / further in the camera's field of view (needs the camera's depth on).
- Errors (a loop, a missing picture, a varying value where a uniform one is needed) go into
  `errors` by node id. The effect still draws, using that input's own value.

`Ir` is a flat SSA list: `ops`, `args`, constants `k`, `aux`, and `vary[i]`, which says whether the
value depends on the pixel. Building hash-conses equal operations and folds constants
(`NodeMath`). A `V` is four IR indices (x, y, z, w). A float puts the same index in all four.

Per-frame inputs are `Ir.inputs` (`InSrc`): `Param` (a socket value), `ColorCh`, `Builtin` (time,
unit, anchor, element box, frame box, seed), `ImgSize`, `Motion` (a Motions node's matrix entry), `Data` (a number of a data node, §4a).
`NodeEnv.inputs` fills them each frame. `NodeEnv.motion(node)` runs the stack's motions through
`Motion.compute` and caches the result per frame.

### 4a. Data nodes (`anim/DataNodes.kt`, `anim/NodeData.kt`)

Nodes that read the scene rather than the picture. Their `GNode.ref` is picked on the card (`DataRefRow` in
`NodeCards.kt`): a bone id of this element's bone system, or a particle system element.

- **Edge distance** (`edge_distance`): plain IR, no new Op, so the CPU and GPU agree. Per pixel it casts *Directions* rays
  of *Steps* alpha samples out to *Range* (element units) and takes the nearest crossing of *Threshold*, interpolated
  between the two samples (so it is smooth, not banded). Outputs Distance (signed per *Side*), Ramp, Glow; a pixel on the
  side that was not asked for reads Ramp 1 / Glow 0. Cost: Directions × Steps samples per pixel.
- **Bone data** (`bone_data`): the element's bone system through `EffectContext.boneSystem` (settings of the element's own Bones effect,
  `EffectContext.boneSettings`) and `EffectContext.boneSystemAt` (the same pose at another loop time, for Move / Speed / Spin over the
  *Window*). Start / End / Angle / Bend / Stretch / Move / Speed / Spin are uniforms (`InSrc.Data`, indices in `NodeData.bone`).
  Distance / Along / Reach are IR from Start and End. **Weight** reads a 48×48 picture (`NodeData.boneWeights`, image id
  prefix `NodeData.BONE_PIC`, served by `NodeEnv.picture` like a Picture node: alpha = the bone's share, painted weights
  when on, else `Jiggle.weights`), taken at each point's *rest* place (not where it has been bent to).
- **Stretch & speed** (`warp_data`): per pixel, from the pose now and a *Window* earlier (`WarpMap`): Move (direction), Speed, Stretch and Squeeze
  (the two main stretches of the deformation there; turning alone is none), and the most of each in the whole element (Top …) as uniforms. *Own motion* adds
  what the element itself moves. Whether it stands before or after the Bones effect decides if the picture is read at rest or posed (`WarpNodes.POSED`).
  The effects of *Moved & stretched* (`WarpFx.TYPES`) are graphs of nodes over the same pictures.
- **Source** (`source`): the picture of what the Mask's selector can pick (`SourceNodes.asMask` / `withMask`: an effect, a layer, a shape…), with Color, Shape
  and Brightness. `SourceNodes.resolve` (before `Masks.resolve`) turns it into grab reads; *Hide* leaves out what it is from.
- **Setting value** (`setting_value`): the value of the setting at the property path in `GNode.ref` (also a pin of Library › Globals), and its part of the range.
  What either is from can be an Input of the effect: `SourceNodes.input(nodeId)` in `NodeGraph.exposed`, shown by `NodeSourceInput`.
- **Particle system** (`particle_system`) and **Particle data** (`particle_data`): read `EffectContext.particles(id, t)`,
  which `FrameRenderer.particleView` fills by running the same simulation as `ParticleDrawer` (place, "leave behind",
  Fake motion) without drawing, in layer pixels. System: alive / total / origin, and per pixel the nearest of up to 48
  live particles (`Nearest of`, spread over the live ones): Distance, Edge, Glow, Color, Size. Data: one particle, picked
  by Number, or Number + the Repeat node's pass (`NodeEnv.iter`), so Repeat draws one pass per particle; Valid = 0 when there
  is none; Velocity compares with the same particle (same birth) one *Window* earlier.
- Per-frame values are cached in `NodeEnv.cache`. A thing that is missing (no bone system, bone or particle) reads as zeros.

**Stages** (`NodeStage`) are where the graph must be cut, because something needs a whole texture:

- `Field(out, v)`: a field rendered into image `out` (one fused shader).
- `Blur(src, out, rx, ry)`: the platform blur on the GPU, the renderer's blur on the CPU.
- `Shader(srcs, out, def, unis)`: a Shader node ([shader-import.md](shader-import.md)). Up to 4 pictures go into one atlas, the
  node's AGSL runs on it (`NodeGpu.shader`). GPU only: the CPU passes picture 0 on. `unis` are plan values, set as uniforms.
- `Stack(src, out, node, ov)`: an Effects node. Its effects are **not** compiled. They are read
  per frame (`NodeEnv.stack`) and run by the renderer itself (`Effects.applyNested`) on a child
  renderer, at most `MAX_NEST` (3, in `EffectRenderer.kt`) levels deep. `ov` are driven values set
  for this run (below).
  An imported shader (`EffectType.SHADER_FX`, `docs/shader-import.md`) can sit in a stack like any effect: its settings come from `Effect.spec` (dynamic per mod), so they get driven-value sockets too; it is picked with "Import shader…" in the stack's add dialog.

The card shows each effect's settings behind the Effects tab's category buttons (on the right here: the sockets are on the left), two to a row (text, gradient, curves, placement,
timing, time offset, mixing). Camera static is the whole Node effect's; "Works on" is left out, as a stack runs on
an image. Switches have sockets too (on while the input is over 0.5): the effect's own, Effect on, Shape only and
Repeat elements.

The Effects node and Motions node add (green +) and paste from their title bar; a long list scrolls. A value's popup
has **Pin** (show it in the Effects tab too), also for a stacked effect's settings.

Only settings that are on screen have a socket (one with a wire in keeps it, at the effect's bar).

The node itself has **Zoom** and **Offset X / Y** inputs: its result (picture and effects) scaled around the
anchor and moved (1 = the element's size), also per Repeat pass.

**Driven effect values** (`anim/EffectDrives.kt`). Every number and switch of every effect in an Effects node card has an input socket (no toggle; `EffectDrives.of`);
it only does something once wired (`EffectDrives.active`). `GNode.drive` is only read from older files. The socket is a factor
0..1, where 0 = the effect's own value and 1 = its "to" value (a node value, shown under the effect's
value while driven). The effects themselves are not changed.

Where the socket shows (view only): while the node's inputs are on the left edge (the default),
a driven value's socket sits on the left edge level with its slider in the card's list, and its
factor slider (shown while nothing is wired in) is a row under the value. Folded, the effect's
bar holds its sockets. The rows are measured (`StackRows` → `NodeStack.rowY`, dp from the list's
top) and read by `NodeLayout.inPos`. With the inputs on another edge they stay rows of the top
section, as before. The computation:

- Factor the same everywhere: one `Stack` stage whose `Override` sets the value
  (`from + (to − from) · t`, rounded for whole-number values) when the frame is drawn
  (`EffectDrives.apply`, called by `NodeEnv.stack` and `NodeReach`).
- Factor per pixel (a texture or field linked): the stack runs once per **level** (the node's
  Levels setting, 2..8) with `t` = 0, 1/(L−1) … 1, and a field stage blends the runs per pixel with
  hat weights around `factor · (L − 1)` (premultiplied), then bakes the result as the node's image.
  Several varying values run every combination of their levels (multilinear blend), at most
  `MAX_RUNS` (16) runs: Levels is lowered to fit, and more than `MAX_VARYING` (4) varying values is
  an error (the rest use their own value).
- Cost: one stack run per level. A level blend is exact at the levels and a cross-fade between
  them, so values that change the picture smoothly (strength, radius, hue, opacity) look right, and
  ones that change its structure (block size, frequency) look like a blend of a few versions.
- Stateful effects (trails, afterimages) see the same effect id once per level in a frame.
- Deleting an effect or turning a drive off drops its drive entries and the wire into its socket.

`NodePlan` holds `ir`, `stages`, the final `out` field (or `outImg`), `errors`, and
`code(v)`: the `StageCode` of a field (its varying instructions only), made once.

---

## 5. Rendering a frame (`anim/NodeFx.kt`, `NodeGpu.kt`, `NodeCpu.kt`, `NodeAgsl.kt`)

```kotlin
val plan = NodePlans.of(g, m)                         // cached
val env  = NodeEnv(this, m, ctx)                      // element box, anchor, time, pictures, motions
plan.uniformPass(env.inputs(plan.ir), vals, …)        // every non-varying value, once, on the CPU
if (!NodeGpu.run(this, plan, env, vals, c)) NodeCpu.run(this, plan, env, vals, c)
```

- **Repeat node** (`ExtraNodes.REPEAT`): if the graph has one (not muted), the compiler stores its
  Count as `NodePlan.repeat` (an IR index, must be uniform) and `firstOnTop`. `drawNodeFx` then runs
  the uniform pass and the renderer once per pass (at most `NodeEnv.MAX_PASSES` = 64), with the
  builtins `ITER` / `ITERS` set (`NodeEnv.iter` / `iters`). Each pass draws over the previous ones
  on the effect's canvas. The plan is the same for every pass: only uniforms change. Cost is linear
  in Count.
  When the Output's **Depth shift** differs between the passes and the camera's depth is on, the copies
  are parallax layers: `NodeCopies` (NodeFx.kt) makes one `DrawItem` per pass, each drawing only its
  pass (`NodeCopies.PASS`) through the camera's view at that depth. Effects after it then run on each
  copy by itself. Nearer copies cover farther ones; the Repeat node's On top only orders equal depths. The
  element itself (blends other than Replace) is drawn with one of them.
- **Room around the element** (`anim/NodeReach.kt`, used by `EffectReach` for `NODE_FX`): how far
  the graph moves the element's picture. For every read of a layer-like image it tries to write
  the read coordinate as an affine function of the pixel (with this pass's uniform values),
  inverts it and maps the element's box through it. It takes the most over every Repeat pass and
  8 times over the loop when something animates, and adds the reach of stage images (a blur's
  spread, an Effects node's effects). Non-affine reads (warps) count 0. Results are cached per
  plan and values.
- **Uniform pass**: every value with `vary == false` is computed once per frame and handed to the
  shaders as one uniform array. That is why animation never touches shader source.
- **GPU** (`NodeGpu`, Android only, needs `GpuEffects`): each stage becomes a `RenderNode` with a
  `RenderEffect` in the frame's display list. A field stage's textures are packed into an atlas
  (one input per `RenderEffect`) and each read clamps to its cell. Shaders are generated by
  `NodeAgsl` from the stage code and cached by source text. A shader the driver refuses runs
  that stage on the CPU (logged under `GpuPorts`).
- **CPU** (`NodeCpu`): the same stage code as a VM over 1024-pixel tiles, one `FloatArray` per
  live register, one tight loop per op.
- Coordinates: 2D, y down. UV is 0..1 over the element's box. Object is centred on the anchor,
  where 1 = the element's size. Sizes are in element units, so the preview, editor and export
  look the same.

### Node previews (pictures over the cards)

`anim/NodeThumbs.kt` plus `EditorViewModel.requestNodeThumbs`. For each node that `shows` a result,
`NodeThumbs.doc(...)` makes a scene with the element alone and the graph viewing that node, and
renders it small. The selected node gets a bigger, optionally animated strip. `signature` (the
node and everything upstream) keys the cache, so an edit redraws only the nodes after it. The
editor shows them in `NodeThumbsLayer` (`NodeEditor.kt`).

---

## 6. The editor (`ui/editor/`)

### Hosting

`EditorScreen.kt` hosts `NodeEditorHost` when `nodeEdit` is set ("Edit nodes" on the effect, or the
Effects tab's "Add a node system" button). It provides:

- `SliderLook.compact` (setting `compactSliders`): every number is one bar with its name and value
  inside (`drawSliderBar`, `NodeLayout.compact`); off: rows and banks of vertical sliders.
- `LocalPropHost`: values open the app's property popup (links, curves, slider range…).
- `LocalStackFxMenu`: an Effects node's "Add effect" opens the real add-effect panel
  (`fxStack` target; tap = try via `vm.tryStackEffect`, ✓/close = keep, ✕ = discard).
- `LocalStackMotionMenu`: a Motions node's "Add motion" opens the Motion tab's add panel
  (`MotionStackReq` with `onTry(prev, name)` / `onUntry` / `onKeep`; `moTried` in the screen).

Every edit goes through `NodeEd` (`NodeEditor.kt`): `change(live, f)`, `setGraph`, `setParam`,
`setColor`, `commit`. `live = true` while dragging and a commit at the end make one undo step.

> **Gotcha:** `NodeEd` reads the mod through `rememberUpdatedState`, so two edits in the same event
> both start from the same (pre-edit) graph and the second wins. Do compound changes as **one**
> `setGraph`/`change` (this is why `MotionStackReq.onTry` takes the previous tried motion).

### Files

| File | What |
|---|---|
| `NodeEditor.kt` | `NodeEditor` (canvas, pan/zoom, toolbar, wires drawing, drops, add menu, node action panel, preview circle), `NodeEd`, `AddReq`, `typeColor`, `ToolButton`, `AddNodePanel` |
| `NodeCards.kt` | `NodeLayout` (all card geometry: `HEAD 28`, `ROW 24`, `PROP 28`, `FOOT 6`; socket positions; widths), `NodeCard`, `SocketDot` (drag = wire, tap), `NodeAction` + `ActionsBody` (the settings panel), `NumField`, `OpPicker`/`OpMenu` |
| `NodeView.kt` | `ScopeView` (the laid-out scope: nodes, groups, sockets, link ends; **hides the Preview node**), `connect`, `insetNode`, `junction`, `cutLinks`, `autoSpace`, `spaceNewLinks`, wire routing (`wireCorners`, `sideCorners`, `wirePolyline`, slopes; `ScopeView.route` picks what a wire is drawn as: `diagonal` turns `WIRE_DIAGONAL` into straight or curved; `around` / `bent` take rounded / curved wires round cards), socket copy/paste |
| `NodeStackCard.kt` | Effects node card (the Effects tab's list inside a node); `StackRows` measures where its rows are (driven values' sockets) |
| `NodeMathStack.kt` | Math / Vector math step list (add, duplicate, move, delete; per-step op picker) |
| `NodeMotionStack.kt` | Motions node card (`NodeMotion` sizes and params, `MotionList`, `MotionItem`, fallback `MotionPicker`) |
| `NodeCurveEditor.kt` | Float curve in-card builder (Joint box, trash, drag joints; card-local coordinates because cards are zoomed with a `graphicsLayer`) |
| `NodeSidePicker.kt` | Sockets box in the settings panel (arrow in = inputs, arrow out = outputs, ⊘ = none, per top/left/bottom edge) |
| `NodeGroupCards.kt` | group and scope port cards |
| `NodeSliders.kt`, `NodeColorPicker.kt`, `NodeIcons.kt` | value controls, color wheel, node looks and op glyphs |
| `ui/common/BlendMenu.kt` | the grouped blend-mode popup (also used by the Effects tab) |

### Behaviour worth knowing

- **Wires**: drag from a socket. A drop near an input links it (`connect`), and a fresh wire on
  the top-left corner opens the add menu linked to it, the usual nodes for its type on top
  (`recommendedNodes`, a Wire joint first). A color goes straight into a vector
  (`convert`), without a node in between. A selected wire puts an orange dot on Add, and the picked node is
  inset into it.
- **Sockets**: tap an output of the selected node to preview it. Dragging an output into the
  top-right corner (shown only while dragging) previews it too. Tap an input to pick it for copy/paste.
- **Pan corner** (`PanZone`, setting `nodePanZone`): a corner at the bottom right where one finger
  moves the view, also with `twoFingerPan`.
- **Deleting**: a node with a wire in and out leaves a joint on them (`deleteLeavingJoints`,
  setting `nodeDeleteJoint`, on by default).
- **Preview**: stored as a `VIEWER` node plus `g.view`, but drawn as a circle on the start of the
  previewed output's wire (`previewMark`). Tapping the circle removes it. `ScopeView` leaves the
  viewer out, so it has no card, wire or hit target.
- **Sides**: `NodeSides` decides which edges hold the inputs and the alternate sockets. Layout
  (`inPos`, `topInPos`, `bottomOutPos`) and routing (`vert(l)` returns side ints) follow it.
- **Thumbnail requests** come from `LaunchedEffect(m, selOne, …)` in `NodeEditor`.

---

## 7. Checklist and pitfalls

- Build and test only `:app` (`export JAVA_HOME=…jdk-17… && ./gradlew :app:compileDebugKotlin
  :app:testDebugUnitTest -q`). The desktop module is low priority and may lag behind (`ST.MATRIX`,
  new ops).
- New op: NodeMath, NodeCpu and NodeAgsl all three, or the CPU and GPU disagree.
- New GNode field that only affects the editor: strip it in `NodePlans.of`'s `shape`, or every edit
  of it rebuilds the plan.
- Use `NodeLib.of(node)`, not `NodeLib.def(node.type)`, wherever sockets matter (stacks).
- Local functions inside `NodeEditor` must be declared before use (Kotlin local scope).
- Cards are scaled with `graphicsLayer`. Pointer positions inside a card are card-local; don't mix
  them with `positionInRoot`/`boundsInRoot` (that broke the speed-curve builder in a card).
- Tests: `test/.../anim/` (`NodeFxTest`, `ShaderNodeTest`, `HlslTranslatorTest`, `DataNodesTest`, `MathStackTest`, `CurveMatrixTest`, `NodeTimeTest`, `VoronoiPosTest`, `RepeatNodeTest`, `EffectDrivesTest`)
  and `test/.../ui/editor/NodePortsTest` (sides, routing).
