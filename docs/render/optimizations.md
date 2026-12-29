# All optimizations

Part of the [render pipeline](../render-pipeline.md). Every shorter way: what it does, when it applies, what it brought. Ideas not built yet are
in [render-ideas.md](../render-ideas.md), Node numbers in [node-performance.md](../node-performance.md).

## How to read the numbers

Settings → Debug → *Speedups* on a nubia NX769J (Adreno 750, Android 16), build `4a76185`, 29 December 2026, one run. Milliseconds per
frame, **without → with**. Differences under about 10 to 15 % are within the noise. A single run cannot tell more.

## Same picture (*Fast GPU paths*)

| Switch in `GpuFast` | What it does | 400 px | 1024 px |
|---|---|---|---|
| `frames` | finished frames stay on the GPU and are not copied to memory | 5.3 → 3.0 | 8.2 → 6.8 |
| `flat` | the last picture is drawn straight into its buffer | 4.2 → 3.5 | 8.4 → 6.2 (camera effect) |
| `areas` | work only where a layer has something: six small elements | 29.9 → 15.8 | 86.4 → 35.2 |
| | the same with large elements | 32.4 → 26.8 | |
| `cull` | leave out what cannot be seen | 14.1 → 2.2 | |
| `direct` | an effect that replaces its layer is not copied | 7.5 → 6.2 | |
| `still` | the unchanging start of a stack is drawn once | 17.0 → 18.9 | 23.6 → 18.7 |
| `timeless` | the same for every effect proven to stand still | 29.1 → 19.0 | 80.2 → 35.2 |
| `starts` | depth slices share the effects before the cut | 248 → 39 | 1902 → 852 |
| `rings` | outline and strong glow in one shader | 10.7 → 7.8 | 36.7 → 23.8 |
| `cells` | empty triangles of Bones left out (in both numbers of `mesh` below) | | |
| `reads` | a layer is read once and not uploaded again | 35.8 → 42.7 | 126 → 123 |
| `encoder` | video frames go straight to the encoder | for memory: Java heap +10…37 → +1.5 MB | |

`reads` and `still` at 400 px came out slower in this run, by less than such rows change between runs. To be watched.

## Slightly different picture (*Fast approximate effects*)

| Switch | What it does | 400 px | 1024 px |
|---|---|---|---|
| `fuse` | color effects in a row in one shader | 3.7 → 5.4 | 9.8 → 5.8 |
| | Node effects that only recolor join too | not measured on a phone yet | |
| `share` | one outline search for several effects | 30.3 → 24.4 | 121.9 → 79.8 |
| `mesh` | Bones as the first effect straight from the picture | 8.2 → 7.0 | 23.9 → 16.8 |
| `light` | Glare in one shader: bloom | 17.7 → 18.9 | |
| | cross | 18.7 → 15.7 | |
| | star | 30.2 → 22.4 | 21.2 → 21.9 |
| `passes` | Neon edges | 11.3 → 5.2 | |
| | Relight | 15.1 → 11.9 | 59.2 → 39.6 |
| `textures` | a node stage with more pictures than the atlas holds (instead of the CPU) | 41.8 → 19.3 | |

`fuse` loses at 400 px and wins clearly at 1024: small pictures are so cheap that the longer shader costs more than the
passes it saves. `textures` is only used when the atlas is too small. Where it fits, the atlas is much faster (7.6 against 28.9).

## Always on

| What | Effect |
|---|---|
| Shadow tendrils on the GPU | 19.2 → 9.4, at 1024 px 73.5 → 31.6 |
| Shaders made ready ahead (`ShaderWarm`) | first frame 19.4 → 5.7, longest 55.1 → 20.4 |
| Kept layers after adding an effect | standing still 27.2 → 8.8, moving 24.0 → 2.8 |
| Repeat node: stages shared by all passes | 10.9 → 5.8, 9.6 → 6.3 and 13.7 → 8.7 |
| Nodes on the CPU on several cores | 202 → 77 |
| Node pictures in the editor | 37.5 → 7.7 |
| Frames that repeat are drawn once (`LoopPeriod`) | up to the number of repeats |
| Frames an edit does not touch are kept (`FrameReuse`) | those frames cost nothing |
| Bones and layer keys worked out once for all threads (`SharedWork`) | no number of its own |
| Grid physics: stops when it has settled, nets kept | nothing to do while effects change |
| Rest in the background | nothing is drawn there |

## Built, but not used

They stay in Settings → Debug, because another chip may give another answer.

| Switch | Idea | 400 px | 1024 px |
|---|---|---|---|
| `ends` | the effect's shader also cuts and blends (`GpuEnding`) | 11.6 → 12.3 | 40.5 → 41.5 |
| `sheets` | Bones moved by a shader inside the frame (`MeshMap`) | 12.2 → 17.5 | 16.3 → 26.2 |
| `copies` | motion blur and trails in one shader (`MovedCopies`) | about the same | |
| `GpuFx.early` | the next frame prepared before its turn | 13.6 → 12.0, before that 12.2 → 12.5 | |
| `GpuFx.gpuSlots` over 1 | several frames on the chip at once | 18 to 20 % slower in exports | |
| `always` | `passes` also where the way before was faster (`GpuFast.older`) | Frayed edges 6.7 → 8.4 | Gold 31 → 37 |

Tried and taken out again: one renderer for all frames (about 8 % faster, but showed old layers).

## What costs the most

In this order, seen from the measurements:

1. **Stops in the middle of a frame**, about 6 ms each: effects the CPU draws, Bones after other effects, layers being kept.
2. **Distance searches** (outlines, bevels, Relight): several passes on a picture twice as wide.
3. **Large layers**: at 1024 px a pass costs roughly 2.5 to 4 times as much as at 400 px.
4. **Many layers**: depth slices, Repeat with depths.
5. Plain color work and math in nodes: hardly anything.

For a fast project: Bones as the first effect, color effects next to each other, unchanging effects before moving ones, and *Shape only* on
where an effect does not have to leave the element.

## Adding one

1. A switch in `GpuFast`: in `set` under *same* or *approximately*. If pixels can change, it belongs into `keyMark`.
2. A row in `DebugSuite` that draws with and without it, and a picture comparison.
3. A software test (`GpuFastTest`, `GpuDrawTest`): right picture. It says nothing about speed.
4. Run Settings → Debug on a phone, at 400 **and** 1024 px. Slower or within the noise: take it out of `set` and add it to the list above.
