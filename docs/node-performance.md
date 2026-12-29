# Rendering speed: measurements and speedups

How a frame is drawn, step by step: [render-pipeline.md](render-pipeline.md).

Benchmark: **Settings → Debug → Node effect benchmarks** (debug and preview apps), part of the full
run too. Run it on the phone, then **Keep as baseline**: later runs show the kept numbers under each
row and in the copied report. Rows are matched by name. A run made after a change to the app shows
the change's effect; phone heat moves the numbers, so compare runs made under similar conditions.

## Phone baseline

nubia NX769J (SM8650), Android 16, preview app 0.16.0, 400 px, heat 0, one run. ms/frame.

Build `4a76185`, 29 December 2026; in brackets the first run, 22 December. The editor's column is left out: until then
the rows were over before the editor keeps anything (an element seen for the first time counts as being edited for
0.4 s), so it measured drawing without kept layers once more. It waits now; fill it in from the next run.

| Scene | GPU | CPU |
|---|---|---|
| Sticker without nodes | 2.2 (2.1) | 3.0 (1.4) |
| Element → Output | 2.3 (2.5) | 3.9 (3.3) |
| One color node | 2.6 (3.9) | 7.1 (20) |
| Math chain of 10 | 2.1 (3.0) | 7.7 (23) |
| Math chain of 80 | 2.9 (4.0) | 8.8 (27) |
| Noise texture, detail 4 | 2.8 (3.5) | 26.3 (172) |
| Voronoi texture | 2.3 (3.1) | 15.8 (84) |
| Four reads of the element | 2.6 (4.5) | 28.1 (154) |
| One blur | 3.2 (5.0) | 20.3 (21) |
| Three blurs | 7.5 (7.9) | 33.2 (78) |
| Repeat 1 × a blur | 5.1 (4.5) | 15.9 (21) |
| Repeat 8 × a blur | 4.6 (10.4) | 23.0 (152) |
| Four Node effects on one sticker | 3.9 (4.5) | 23.5 (85) |
| Six shapes with the same graph | 7.0 (7.7) | 30.3 (132) |
| Math chain of 10 at 256 px | 1.8 (2.4) | 3.8 (10) |
| Math chain of 10 at 512 px | 2.6 (4.2) | 8.7 (37) |
| Math chain of 10 at 1024 px | 8.0 (9.5) | 34.7 (145) |

Plan look-up 0.1 µs for a small graph, for 80 nodes and for 30 graphs in turn (3, 142 and 170 µs).

What it says:

- **Per-pixel work is cheap on the GPU.** Extra blurs (about 1.5 ms each) and Repeat passes (about
  0.85 ms each) cost the most. At 400 px items 7 and 8 below can save little: four Node effects are only 1.5 ms
  above one.
- **The CPU items (1–3) matter only where the CPU draws**: the desktop app, fallbacks and tried effects.
- **To look into first:** *Grab with layers below* (Benchmarks section) takes 4.9 ms with nothing
  kept and 17.1 ms as the editor plays it. Not yet explained. A guess from the code: keeping a layer
  draws on the GPU mid-frame, which voids the copied grab and the picture below it, so both are drawn
  again (`GrabScope`, `recordFrame`).

## Cloud machine (CPU path only)

Desktop-class JVM under Robolectric, 4 cores, 400 px, 3-frame medians. These are **not phone
numbers**, and there is no GPU here.

| Scene | CPU ms/frame |
|---|---|
| Sticker without nodes | 2.8 |
| Element → Output | 4.9 |
| One color node | 15.3 |
| Math chain of 10 / of 80 | 16.1 / 16.1 |
| Voronoi texture | 49 |
| Four reads of the element | 88 |
| Noise texture, detail 4 | 172 |
| One blur / three blurs | 22 / 52 |
| Repeat 1 × / 8 × a blur | 19 / 100 |

## CPU path (desktop app, CPU fallback, tried effects, small previews)

1. Done: field stages run on several cores (`NodeCpu.parallel`).
2. Done: the element read at the pixel's own place is copied, not sampled (`NodeCpu.texels`).
3. Each stage allocates a new pixel array and bitmap every frame, and a blur converts pixels →
   bitmap → pixels. `ScratchPool` would avoid the arrays. Not measured.

## Both paths

4. Done: Repeat draws what does not depend on the pass once (`NodePlans.reusePasses`).
5. Done: the plan look-up keeps its key with the graph, and goes by the settings map itself while
   nothing in it is animated (`NodePlans.of`).
6. Done: the plan cache holds 128 graphs (it was 24).

## GPU path (from reading the code, not measured)

7. Done for graphs that only recolor (one field, reading nothing but the element's own pixel, at most 160
   operations): several in a row, and color effects between them, go into one shader (`NodeGpu.pixelCode`,
   `GpuFuse`, at most 6), with the setting of the slightly different paths. Rows in Debug > Speedups; not measured on
   a phone yet. Every other Node effect, and every stage in it, is a render node of its own.
8. A stage that reads several images copies each into an atlas every frame, even when they are
   the same as last frame (pictures of other elements, the element of a still sticker).
9. Done: `EdgeClamp.source` keeps the rewritten shader text per source.

Compare **Element → Output**, **One color node**, **Three blurs** and **Four Node effects** on the
phone first: they show what a stage costs on the GPU and so whether 7 and 8 are worth doing.

### Effects on the CPU still

Of the pixel effects (`GenK.Pass`) only Crumble has no shader: its grains land on each other. A
runtime shader may not grow past a fixed size with its loops written out ("program is too large"):
Circle packing, Downpour, Pixel outline and Sketch layers had one that never compiled and were
drawn on the CPU; they are chains now. `FastShadersTest.everyShaderCompiles` finds such a shader.

### An effect added on top

The editor draws an added or tried effect onto what is kept of the element (`FrameRenderer.kept`):
its finished layer from before (`ElementKeys.keyWithout`), or the longest start of its effect stack.
The effects below run again only when none of that is kept, or when it was kept with less room around
the frame than the new effect needs. Moments of a moving element are drawn once and not kept (keeping
each costs graphics memory), so there the first effect tried draws the ones below it once more and
keeps them for the next. Settings -> Debug: "Add an effect ..." and "Try three effects ...".

### Less work per frame and per edit

- `GpuFast.fuse`: color effects one after the other go into one shader (`GpuFuse`, at most 6): the
  recolor and mask ports and the color matrices, blended by Replace, Over, Multiply or Screen.
- `GpuFast.share`: a distance search serves later effects of the stack while those in between only
  repaint the layer (`GpuDistance.REPAINT`, checked by `OutlineKeptTest`), at most 3 of them. Every
  effect starts from the result of the one before, so outlines, glows and warps end the sharing.
- `GpuFast.flat`: the finished frame, a kept layer and a picture read back are drawn straight into
  their buffer, not first into a texture as big and then copied. A camera effect's result is the frame.
- `GpuFast.areas`: a layer knows the part of it with anything in it (`Layer.area`, null = not known).
  Effects that leave clear pixels clear or are cut to the layer, blends, masks and blurs (with their
  reach) are clipped to it, so the shader runs for the sticker and not for the whole frame. An effect
  that says nothing has no area, and the next works on all of the layer, as before. Finished layers
  are kept cropped to it (`PartLayer`), so more fit in the memory. Checked by `LayerAreaTest`.
- `GpuFast.cull`: elements faded out, or outside the frame with only color effects and masks, are not
  drawn.
- These three belong to the paths that keep the picture ("fastGpu"). Not measured on a phone yet: rows
  in Debug > Speedups. That a clip also bounds a render effect's work is how Android's renderer is
  understood to work; if it did not, the picture would be the same and only the gain smaller. A blur
  worked out for a smaller region may round differently, by about one level.
- `GpuFast.still`: the start of a stack that looks the same all loop long, on an element that stays in
  place, is drawn once; Node stages read kept pictures in place instead of copying them to the atlas.
- `GpuFast.timeless`: any effect found not to change over time (`LoopPeriod.TIMELESS`, about 960) counts for
  that, with the settings it was found with; before it was some 26 common ones. Not those that look at how
  the element moves (`EffectNeeds.MOTION`); one that looks at what the camera sees (`EffectNeeds.VIEW`) is kept per
  view. `EffectNeedsTest` draws every effect to find both lists.
- `GpuFast.starts`: an element in depth slices, or in copies at depths of their own, is drawn once per slice. The
  effects before the Node effect that cuts it draw the same picture in all of them: drawn once per frame
  (`SharedStarts`), one picture per element at most, let go after its last slice, counted when the scene is
  drawn in pieces. Slices, their number and limits stay as they were.
- `GpuFast.rings`: an outline (up to 96 copies of the shape) and a glow stronger than 1 are put together by one
  shader (`TintedCopies`), rounded where the copies were.
- `GpuFast.encoder`: video frames are drawn into the encoder's own buffers (`GpuVideo`, Android 14+) instead of
  read back, converted and copied into it. They wait as hardware bitmaps: graphics memory, neither Java nor native
  heap. The first video of a size is read again and compared with its first frame; if it looks wrong or anything
  fails, videos go through the CPU as before until the app starts again.
- These four are not measured on a phone yet: rows in Debug > Speedups (the video one also gives the Java heap).
- `FrameReuse`: after an edit, frames in which the changed elements are not seen before or after are
  kept, when nothing else depends on them.
- An effect or motion held in an add menu: only the next 10 frames are drawn ahead until it is kept.

## Loop optimizer and project benchmark

`core/.../anim/LoopPeriod.kt` finds what repeats within the loop (an effect with 3 cycles, a motion
3 times a loop) and draws it once: exports and the editor's frame cache reuse whole frames when the
scene repeats, and a repeating element reuses its layer when others do not repeat. It only reuses
what is proven (`LoopProbeTest` draws every effect one period apart; node graphs are compared by
their per-frame values) and only when the frame count divides: 30 frames with 3 repeats draws 10,
40 frames with 3 repeats draws 40.

Settings → Debug → "Benchmark your projects: what costs the most" times each project as the editor draws it (frame
dips included), ranks what taking out each element or effect saves, and checks reused frames on
the device's graphics chip.

Each part is timed between two runs of the whole project, and the figure is the median of three such
rounds, because the phone's speed drifts by more than most parts cost. "equal runs a to b" in the
result is how far the whole project came out apart: savings smaller than that say nothing. The third
loop shows how it plays once everything worth keeping is kept.

## One shader instead of many pictures

Approximate paths (Settings: "Fast approximate effects", except `copies`), each with a row in Debug > Speedups. The
shaders' output is tested in software (`OnePassTest`, `FastShadersTest`). On the phone (0.16.0-preview,
400 px, ms/frame): Neon edges 12.3 to 6.3, Relight 13.0 to 10.4 (before its height was
blurred in passes of its own; not measured since). Shadow tendrils (`GpuFast.tendrils`) are always on the GPU, like most
effects: one search from the shape's outline gives the distances outside and inside; the switch is there to compare. **`copies`
is in no setting**: it saved nothing beyond the noise (afterimages 8.0 to 9.8, reflection 3.2 to 3.1,
two equal runs 3.5 and 4.4), so it only runs in Debug > Speedups.

| Switch (`GpuFast`) | What | Instead of |
|---|---|---|
| `copies` | Motion blur, trail, afterimages, infinite zoom (`MovedCopies`) | one blended picture per copy |
| `copies` | Water reflection | one clipped picture per 3 px of height |
| `passes` | Neon edges, Relight, Smoldering edges (`GpuPassesEdges`); 18 effects that need several passes (`GpuChains`: Inflate, Gooey, Morph to shape, Neon sign, Snow-covered, Frayed edges, ...) | read back, drawn on the CPU, uploaded |
| `passes` | the surface of the materials (Gold, Plastic, Clay, ...) and Wigglegram's shape depth, blurred once (`GpuPassesEdges.relief`) | about 100 distances read per pixel, up to 1.4 % of the pixels visibly off (`FastShadersTest.materials`) |

Bones keep the weights of their mesh between frames (`MeshWeights`): this helps while the element
stays in place and only its bones turn; a moving element works them out per frame as before.

Shaders that need the distance both outside and inside the shape can use `GpuDistance.both` (Neon
sign is still on the CPU and could).
