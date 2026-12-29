# On the graphics chip

Part of the [render pipeline](../render-pipeline.md). How `GpuFx`, `NodePool` and `ShaderPool` get a recorded frame drawn, and what
to watch for on phones.

## Nodes

A layer is a `RenderNode`: a list of drawing commands. Nothing is drawn while an element is put together. Effects are set on the
node (`RenderEffect`), and Android draws everything in one go at the end.

- **New nodes for every frame** (`NodePool`). Android keeps what a node's effect gave; a node used again in the next frame could
  show the old picture.
- Every layer is a compositing layer of its own. The exception is the last node of a frame or kept layer: without an effect
  on it, it is drawn straight into the buffer (`GpuFast.flat`), which saves one full copy.
- The pool counts what the recorded layers will need (`pending`). That decides when the [frame is cut into pieces](frame.md#5-pieces).
- Buffers and bitmaps a frame uses are held until it is drawn, then let go of together.

## Two ways to a picture

| | Android 14 and later, with the native core | before |
|---|---|---|
| Draws into | a `HardwareBuffer` of its own, with its own renderer and fence | `ImageReader` targets, up to 4 sizes with 2 images each |
| Copied to memory by | native code | mapping the buffer on the CPU (about 5 % faster than copying it on the GPU) |
| Kept layers, frames staying on the GPU, video to the encoder | yes | no |

- The renderer is made new each time. Used again, it was about 8 % faster but showed stale layers. Before Android 14 not
  resetting it kept textures allocated and could make the window flash white.
- A frame Android drops is drawn once more with a new renderer.
- Buffers of the current frame size are used again (up to 8), other sizes are freed.
- Waits end after 5 s with an error instead of hanging.

## What a call gives

| Call | Gives | Used for |
|---|---|---|
| `render` | a bitmap in memory | thumbnails, GIF and WebP, older phones |
| `frame` | a hardware bitmap that is never copied | the preview. If this fails once, frames are read back from then on |
| `read` | the pixels **and** the picture on the GPU | effects the CPU draws |
| `keep` | a buffer that stays | kept layers, pictures for nodes and Bones |
| `piece` | a part of a frame | frames too large for one go |
| `into` | drawing into a given buffer | the video encoder |

## Reading back

Anything that needs pixels in the middle of a frame stops it: the GPU has to draw, the CPU waits, then it goes on. On the phone
measured one stop is about 6 ms, whatever the size.

It also **empties every node that was drawn**. `GpuFx.drawn` counts the draws of a thread, and whoever holds on to a node
compares the number:

- a distance search from before is not used any more;
- a shared start becomes a real picture the second time;
- grab copies are void, and the frame is recorded again without them;
- the depth picture is drawn again.

The layer that was read is recorded again from its picture. When several layers have to be read, they are made independent first
(`detach`), otherwise reading one would empty the next.

## Taking turns

Workers record their frames and copy them back at the same time, but only one frame is on the chip (`gpuSlots` = 1). That took 6 % off
an export frame. With 2 or 3 frames on the chip it took 18 to 20 % longer: each holds textures of its own.

- The frame for the screen goes first (`livePriority`), workers wait.
- Once that frame is with the GPU (`liveOnChip`), a worker may already prepare the next.
- `early` (preparing even sooner) is off: the difference was within the noise.

## Shaders

- `ShaderPool` keeps compiled shaders per thread, by source text, 160 of them. A shader object is handed out **once per frame**:
  the values belong to the object, and two layers with the same effect need two. Android takes a copy when a shader is
  attached, so after the frame it can be used again.
- Values are uniforms and never part of the source. A source with a number in it would be compiled again for every value.
- Loops are written out for their highest count. So sources come in a few sizes (8, 32, 64, 96 copies), not one for each count.
- The driver compiles at the **first draw**, not when the shader is made. That is why [shaders are warmed up](preview-export.md#shaders-made-ready).
  A draw over 40 ms is logged as a probable compile.
- **Edges** (`EdgeClamp`): backgrounds and camera scenes are read as if their edge went on, everything else as clear outside. The
  source is rewritten for it, and the last 512 rewritten ones are kept.

## If something fails

| What | Then |
|---|---|
| One shader is refused | that effect, combination or node stage takes another way or the CPU; remembered |
| A whole frame fails | GPU off until the app starts again or the setting is switched off and on |
| Keeping a layer fails | nothing is kept any more, frames are still drawn on the GPU |
| Video straight to the encoder fails or looks wrong | videos go through the CPU |

*Settings › Debug* shows the reason and can try again.

## Phone nuances

Found on an Adreno 750, with Android 16:

- **Half floats**: a constant over 65504 is wrong in a shader even if all variables are full floats. One 24 bit number in the color bytes
  came back wrong for that reason; byte by byte it is right.
- **Software agrees too easily**: the test renderer has neither that problem nor kept layers or hardware buffers. A path is only
  done once Settings → Debug ran on a phone.
- **Memory mappings**: a process may have about 65,000. Every buffer takes several, so the number of kept things is limited as well
  as their size.
- **Extra passes are not free, merging is not always faster**: a pass at 400 px is so cheap that a longer shader can lose to
  two short ones. That is why each way has a switch and a row in the benchmark.
- **Heat**: a warm phone draws slower. Compare only runs made right after each other, and look at the heat in the report.
