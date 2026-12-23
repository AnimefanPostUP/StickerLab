# Node effect render pipeline: where time can be saved

Benchmark: **Settings → Debug → Node effect benchmarks** (debug and preview apps), part of the full
run too. Run it on the phone, then **Keep as baseline**: later runs show the kept numbers under each
row and in the copied report. Rows are matched by name. A run made after a change to the app shows
the change's effect; phone heat moves the numbers, so compare runs made under similar conditions.

## Phone baseline

nubia NX769J (SM8650), Android 16, preview app 0.16.0, 400 px, heat 0, one run. ms/frame.

| Scene | GPU | editor | CPU |
|---|---|---|---|
| Sticker without nodes | 2.1 | 1.9 | 1.4 |
| Element → Output | 2.5 | 2.7 | 3.3 |
| One color node | 3.9 | 2.7 | 20 |
| Math chain of 10 / of 80 | 3.0 / 4.0 | 3.1 / 6.1 | 23 / 27 |
| Noise texture, detail 4 | 3.5 | 4.3 | 172 |
| Voronoi texture | 3.1 | 4.1 | 84 |
| Four reads of the element | 4.5 | 5.6 | 154 |
| One blur / three blurs | 5.0 / 7.9 | 6.0 / 8.8 | 21 / 78 |
| Repeat 1 × / 8 × a blur | 4.5 / 10.4 | 6.1 / 11.5 | 21 / 152 |
| Four Node effects on one sticker | 4.5 | 4.5 | 85 |
| Six shapes with the same graph | 7.7 | 9.9 | 132 |
| Math chain of 10 at 256 / 512 / 1024 px | 2.4 / 4.2 / 9.5 | 3.9 / 5.4 / 9.7 | 10 / 37 / 145 |

Plan look-up 3 µs (small graph), 142 µs (80 nodes); 30 graphs in turn 170 µs against 16 µs for 20.

What it says:

- **Per-pixel work is cheap on the GPU.** Extra blurs (about 1.5 ms each) and Repeat passes (about
  0.85 ms each) cost the most. Items 7 and 8 below can save little: four Node effects are only 1.5 ms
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

1. **Field stages run on one thread** (`NodeCpu.field`). Splitting the rows over the cores, tried as
   a throwaway patch: noise 155 → 47 ms, Voronoi 43 → 16 ms, four reads 86 → 31 ms. Light graphs
   did not gain reliably, so give it a threshold. Exports already draw frames in parallel, so there
   it should stay single-threaded.
2. **Reading the element at the pixel's own place goes through the bilinear sampler**
   (`NodeCpu.sample`). Copying the texel when the coordinates are plain X, Y, tried the same way:
   math chain 16.1 → 9.4 ms. Small change, same picture.
3. Each stage allocates a new pixel array and bitmap every frame, and a blur converts pixels →
   bitmap → pixels. `ScratchPool` would avoid the arrays. Not measured.

## Both paths

4. **Repeat redraws everything in every pass**, also stages that do not depend on the pass
   (`drawNodeFx`): the blur in the Repeat rows above costs about 12 ms per extra pass. Stages whose
   inputs do not use `ITER` could be drawn once and reused.
5. **The plan look-up builds its key each time** (`NodePlans.of` copies every node and link, then
   hashes them): 3 µs for a small graph, 87 µs for 80 nodes, per effect per frame, and again for the
   depth shift and reach. Remembering the key per graph instance removes it. A small gain.
6. **The plan cache holds 24 graphs.** A scene with more distinct ones compiles them again every
   frame (30 graphs in turn: 89 µs per look-up against 16 µs for 20). A larger limit is a one-line fix.

## GPU path (from reading the code, not measured)

7. Every Node effect, and every stage in it, is a render node of its own; Node effects never join
   `ShaderChain`, unlike many built-in effects. A graph that is one field stage over the layer could
   be chained, and several in a row would then draw in one go.
8. A stage that reads several images copies each into an atlas every frame, even when they are
   the same as last frame (pictures of other elements, the element of a still sticker).
9. For layers that fill the frame, `EdgeClamp.source` rewrites the shader's source text on every
   use. Keeping the rewritten text per source would avoid it.

Compare **Element → Output**, **One color node**, **Three blurs** and **Four Node effects** on the
phone first: they show what a stage costs on the GPU and so whether 7 and 8 are worth doing.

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

