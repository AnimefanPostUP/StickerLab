# Node effect render pipeline: where time can be saved

Benchmark: **Settings → Debug → Node effect benchmarks** (debug and preview apps), part of the full
run too. Run it on the phone, then **Keep as baseline**: later runs show the kept numbers under each
row and in the copied report. Rows are matched by name. A run made after a change to the app shows
the change's effect; phone heat moves the numbers, so compare runs made under similar conditions.

## Measured (CPU path only)

Desktop-class JVM under Robolectric, 4 cores, 400 px, 3-frame medians. These are **not phone
numbers**, and there is no GPU here: the GPU column has to come from a device.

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
