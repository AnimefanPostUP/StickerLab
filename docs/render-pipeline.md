# The render pipeline

How one frame gets from the project to the screen or into a file. The node graphs have pages of their own:
[node-system.md](node-system.md) (code map) and [node-performance.md](node-performance.md) (measurements and
speedups). File names are in `core/src/main/java/com/subspace/stickerlab/anim/` unless a path is given.

## 1. The big picture

```
AnimDoc (project) + loop time t
   │
   ├─ evaluate      SceneEval: curves, links, motions, bones, parents → where everything is at t
   │
   ├─ order         back to front; masks and unseen elements left out; depth slices and copies added
   │
   ├─ per element   picture → layer (with room around the frame) → effect stack → finished layer
   │
   ├─ compose       each layer through the camera at its depth, with opacity and blend mode
   │
   ├─ camera fx     the camera's effects on the finished picture (with a depth picture if they need it)
   │
   └─ frame ──────▶ preview (screen) │ GIF │ WebP │ MP4 │ PNG
```

`FrameRenderer` does all of it, for the preview, the exports and the thumbnails alike. Rules that hold everywhere:

- **Every frame can be drawn on its own.** Nothing carries over from the frame before, so frames can be drawn in
  any order and on several threads, and the loop has no seam. Buffers are the one exception (section 7).
- **Time is the loop time** t from 0 to 1. Everything repeats a whole number of times per loop.
- **One renderer per thread.** A `FrameRenderer` owns its bitmaps and render nodes; the caches are shared.

## 2. Two ways to draw: GPU and CPU

| | GPU | CPU |
|---|---|---|
| Used for | preview and exports on a phone | unit tests, small frames, when the GPU is off or failed |
| A layer is | a `RenderNode` (`NodeLayer`): recorded, not drawn yet | a software bitmap (`BitmapLayer`) |
| Effects | `GpuEffects`: AGSL shaders and the platform's blur | `EffectRenderer`: Kotlin on pixel arrays, the reference |
| Drawn | the whole frame in one pass at the end | at once, step by step |

- The GPU is used from 200 px up (`MIN_GPU`), if *Settings › Performance › GPU rendering* is on.
- If a GPU frame fails, the GPU is switched off for the session and the CPU draws. Switching the setting off and on
  tries again. A single shader the driver refuses only sends that effect or node stage to the CPU.
- The two look alike but are not equal to the pixel (rounding, a true Gaussian blur, other noise patterns).
- **Reading back** (GPU → bitmap in the middle of a frame) is the expensive exception: it forces the GPU to draw early
  and empties the nodes recorded so far (`GpuFx.drawn` counts it, so nobody relies on an emptied node).

## 3. Evaluate the scene

`SceneEval` holds what the document looks like at one moment:

1. Values driven by curves, links and variables get their value at t. *Fake time* containers turn t first.
2. For each element: rest place → motion stack, top down → the parent's space → world matrix (`ElementState`).
3. Bones are solved over the whole loop (they swing with what the element felt before), then posed at t.
4. Each element gets its depth: its place in the order plus its own depth, and from that its camera view.

Results are remembered per moment (up to 256), because trails and motion blur ask for other moments too.

## 4. What gets drawn

`drawScene` goes through the elements back to front and makes a list of draw items.

- Elements used only as a mask, hidden ones, and those with nothing to see in the frame are left out (`GpuFast.cull`).
- **Depth copies and slices.** With a field of view, a Repeat node whose passes have different depths becomes one item
  per pass. A Depth shift that differs per pixel cuts the element into slices (`DepthSlices`): up to 32 per picture,
  about 96 layers in a frame, then fewer slices per element. Slices can go in between other elements.
- **Bundles.** Neighbors that have not changed for a while are drawn into one kept layer
  (*Layer Pre Merging*, `LayerHistory`), so an edit redraws one element and not the scene.
- **Pieces.** A frame of many big layers would need more graphics memory than a phone has. After about 384 MB of
  recorded layers (`NodePool.PIECE_BYTES`) the scene so far is drawn, its layers are freed, and the rest goes on top.

## 5. One element

`drawElementNow` makes an element's finished layer:

1. **Room.** Afterimages, blurs, glows, lenses and a moving camera need picture from outside the frame. `EffectReach`
   (what an effect spreads) and `SampleReach` (what it reads from elsewhere) work out how much; the layer gets that
   much room on each side, up to 4096 px in all on the GPU.
2. **Picture.** The sticker, text, shape or particles drawn with the element's matrix. A Panel starts empty.
3. **Effects node**, first card first. Each effect: input layer → result → clipped to the element or to its *Where*
   → timed by its *When* → blended onto the layer with its blend mode and opacity.
4. The finished layer goes on to composing. **Screen space** effects are kept for after the camera.

Shorter ways through the stack:

| Way | What it does |
|---|---|
| `ShaderChain` (*exact distortions*) | Warps and recolors are plugged into each other as one shader, so nothing is resampled and nothing has an edge. Exports, and always for Panels; in the preview by setting |
| `GpuFuse` | Up to 6 color effects in a row run as one shader |
| `GpuDistance` | The distance to the shape's edge is found once and used by later effects, as long as the outline stays |
| `TintedCopies` | An outline or strong glow is one shader instead of up to 96 copies |
| `GpuChains` | Effects that need several passes (Gooey, Inflate, Neon sign…) stay on the GPU |
| `Areas` | Effects work on the part of the layer with something in it, not on all of it |
| `SharedStarts` | What the slices or copies of an element have in common is drawn once per frame |

A **Node effect** is one card of the stack. Its graph is compiled to a plan of stages: everything that only needs the
pixel itself becomes one shader; a blur, a picture read elsewhere or an Effects node starts a new stage.
Changing a value does not compile anything, only changing the wiring does. See [node-system.md](node-system.md).

## 6. Compose and camera

- Every layer is drawn once into the frame: camera view for its depth, opacity, blend mode.
- **Depth or parallax:** *Depth* scales far elements down and moves them less; *Parallax* only changes how much they
  move, and can be inverted. Camera effects that merely move the picture (Handheld, Crash zoom…) are folded into the
  camera's view, so they show what is outside the frame instead of an empty edge (`CameraMoves`).
- **Depth picture:** if a camera effect or Depth node asks for it, a second picture is drawn along with each element
  filled with its distance (near dark, far white). *Depth output* nodes draw into it.
- **Grab writes** hand on an element's picture. If it was drawn already, its render node is used again; otherwise it is
  drawn when it is read. If something was read back in between, the frame is recorded once more without that shortcut.
- The camera's effects run last, on the finished picture.

## 7. Buffers

*Buffer write*, *Buffer read* and *Trail* carry a picture to the next frame. To keep the loop seamless, the frames
before are run first: the last **History** frames (*Limited*, the default) or the whole loop. They are drawn on the CPU
and only for the elements that write. Meanwhile the preview shows a first pass (the purple bar shows the progress).

## 8. What is kept

| Cache | Holds | Key / limit |
|---|---|---|
| `LayerCache` | finished element layers, starts of effect stacks and bundles, in graphics memory (Android 14+) | what the layer depends on (`ElementKeys`) + time + size; at most 600 layers, limited by the setting and by free memory. A layer is kept the second time it is asked for |
| Frame cache (`EditorViewModel`) | finished preview frames | a quarter of the *Cache memory* setting; longer loops keep a window ahead of the playhead. The last few documents stay, so undo shows at once |
| `ShaderPool` | compiled shaders | source text |
| `NodePlans` | compiled node graphs | wiring and settings; 128 graphs |
| `StickerCache` | pictures scaled and keyed for the frame size | picture and size |

**What stays still is drawn once.** `LoopPeriod` knows which effects do not change over time (964 types, with the
settings they were checked with) and which repeat within the loop. The unchanging start of a stack is kept for all
frames (`GpuFast.still`, `timeless`), except for effects that look at the element's motion; those that look at the
camera's view are kept per view (`EffectNeeds`). If the scene repeats, whole frames are reused. Only what tests have
proven counts: `LoopProbeTest`, `EffectNeedsTest`.

**After an edit** the editor keeps frames in which the changed element is not seen (`FrameReuse`), and the layers below
the edited effect.

## 9. The preview

1. An edit makes a new document. The frame on screen is drawn first, on its own thread.
2. After 0.12 s without another change, workers draw the rest of the loop ahead of the playhead. Something held in an
   add menu only gets the next 10 frames until it is kept.
3. With *Fast GPU paths* the finished frames stay on the GPU as hardware bitmaps and are never copied to memory.

*Power save* draws only the frame shown while paused. *Performance mode* and *Draft preview* leave out or coarsen heavy
effects in the preview only.

**Off the screen** (`EditorViewModel.away`) nothing is played or drawn ahead; exports go on.

**Shaders made ready** (`ShaderWarm`): the driver compiles a shader when it is first drawn, which holds up the first frame
with a new effect. So effects are drawn once before, 200 px and unseen: the one being tried (shown by the CPU meanwhile,
`CpuTry`), those in view in the add menu once it rests, and after opening a project what is off or hidden in it. *Power
save* leaves only the first. "First frame of an effect" in Settings → Debug → Speedups measures it.

**The app's own code** is listed in `app/src/main/baseline-prof.txt`, by package: Android compiles it ahead instead of learning
what is used. For an APK installed by hand that happens in the background after the first start, mostly while the phone charges.

## 10. Export

All exports draw at the output size with exact distortions, on up to 6 workers in order (`ParallelFrames`). A new frame
only starts while the Java heap is under 70 % full; one that runs out of memory is drawn again alone. Frames that repeat
are drawn once.

| Format | Way |
|---|---|
| GIF | each worker reduces its frame to a palette (optional dither) and compresses it, in native code where available; frames are written in order |
| WebP | full colors and soft transparency; each worker compresses its frame |
| MP4 (H.264) | the loop is encoded once; more loops are copies of the encoded data |
| PNG | one frame |

**Effects of one shader** (`GpuEnding`): they cut their result to the layer and blend it in that shader, instead of drawing
it, cutting it and blending it in pictures of their own. A new effect gets this by going through `GpuEffects.whole`. Off:
it was no faster on an Adreno 750 (`GpuFast.ends`, Settings → Debug compares it).

**Not everywhere** (`GpuFast.older`): Gold, Gummy jelly, Frayed edges and Stencil graffiti, and Anamorphic streaks in frames
under 700 px, were slower with the passes of *Fast approximate effects* and keep the way before. Settings → Debug still
measures both ("not used, was slower").

**Taking turns** (`GpuFx.drawInto`): one frame is on the chip at a time, but the next ones are prepared up to their turn,
also while the frame on screen is being drawn (`liveOnChip`). Off as well, for the same reason (`GpuFx.early`).

**Bones** (`MeshCells`, `MeshMap`): a mesh costs by its triangles, not by the size of the frame. Triangles with nothing of the
picture in them are left out (`Spots` knows where it is clear). If Bones is the element's first effect, the mesh is drawn
straight from the picture, in one go; after other effects the layer is drawn first, on its own (the way
through the maps of `MeshMap` was slower on an Adreno 750 and is only in Settings → Debug). So Bones first is
the fastest order.

**Grid physics** (`GridPhysics.settle`): worked out on the processor; the graphics chip is tried only when that is slow, and
used if it is faster there.

**Video on Android 14+** (`GpuVideo`): frames stay on the graphics chip and are drawn into the encoder's own buffers. No
frame is read back, and none waits on the Java heap. The first video of a size is checked against its first frame. If
it looks wrong or anything fails, videos take the way through the CPU until the app is started again.

## 11. Switches

| Setting (*Performance*) | Default | Effect |
|---|---|---|
| GPU rendering | on | off = everything on the CPU |
| Fast GPU paths | on | the ways meant to give the same picture: frames kept on the GPU, still parts drawn once, areas, shared starts, one-pass outlines, video straight to the encoder |
| Fast approximate effects | on | ways that can differ faintly: fused colors, shared distances, bones, glare, multi-pass effects |
| Exact distortions | off | the preview chains warps as exports do |
| Layer Pre Merging | on | bundles around the edited element |
| RAM saver (*Memory*) | off | layers that draw in under 2 ms are not kept |

Each fast path is a switch in `GpuFast`. *Settings › Debug* (debug and preview apps) compares it with the old way, for
speed and picture.

**State of the measurements:** the latest four (all still effects, shared starts, one-pass outlines, video straight to
the encoder) are checked in software tests but **not yet measured on a phone**.

## 12. Rules when changing it

- The CPU version of an effect is the reference; a GPU port must look like it ([EFFECTS-GUIDE.md](../EFFECTS-GUIDE.md)).
- Anything an effect looks at must be part of the layer's key, else an old layer is shown.
- Do not read back in the middle of a frame if there is another way.
- A new fast path gets a switch in `GpuFast` and a row in `DebugSuite`.
- *Settings › Debug › Find delays* draws 64 px frames: what they take is overhead, not pixels. Look there for stops in the
  middle of a frame, steps repeated too often and what is worked out again after an edit.

## Checking the GPU's pictures without a phone

`GpuFx.inTests(true)` draws whole frames the GPU's way with Android's own renderer in software (Robolectric, sdk 35).
`GpuDrawTest` uses it: every effect has to draw without an error (one that fails is left out of the frame without a
word), and the comparisons of Settings → Debug run with `DebugSuite(size, rounds = 0)`. It says nothing about speed, and
drawing straight into graphics buffers (frames that stay on the chip, kept layers) is not part of it.

Found that way: every frame needs **new RenderNodes** (`NodePool`). Android keeps what a node's effect gave, and a node
used again in the next frame could still show the old picture.

What software does not show: **constants past 65504** (the most a half float holds) in a shader. Numbers kept in a
picture's colors as one 24 bit number were fine here and wrong on an Adreno 750. `GpuChains` keeps them byte by byte;
"Numbers kept in colors" in Settings → Debug measures both.
