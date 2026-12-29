# The effect stack

Part of the [render pipeline](../render-pipeline.md). How an element's effects are drawn, which shorter ways exist and when
each is taken. Numbers measured on a phone are on the [optimizations page](optimizations.md).

## The order of decisions

`FrameRenderer.drawElementNow` tries these from top to bottom:

```mermaid
flowchart TD
    A[Element at time t] --> B{Finished layer kept?}
    B -- yes --> Z[Use it]
    B -- no --> C{Whole stack possible<br>as one chained shader?}
    C -- yes --> D[ShaderChain]
    C -- no --> E{Effect being tried<br>in the add menu?}
    E -- yes --> F[CPU draws it over<br>the kept layers below]
    E -- no --> G{A start of the stack kept<br>or shared by copies?}
    G -- yes --> H[Go on from there]
    G -- no --> I[Draw the picture]
    H --> J[Remaining effects]
    I --> J
    J --> Z
```

- **Chained**: only with *Exact distortions* (always in exports and for Panels). If a stack turned out not to be possible that
  is remembered, so it is not tried again each frame. The attempt stops at the first effect that cannot join.
- **Tried effect** (`CpuTry`): an effect held in the add menu is shown by the CPU at first, because its shader may take the driver
  a tenth of a second to compile. The shader is made ready meanwhile.
- **Starts of a stack**: the longest kept one is used. That can be a prefix (the effects before the edited one) or the finished
  layer without later effects. One kept with more room also fits: its middle is used.
- **Edited effect**: while an element is selected, the effects *below* the one being changed are kept as a layer of their own
  (`hotEffect`). Dragging a slider redraws only from there on.

## One effect

`apply` in `EffectRenderer` goes through the cards, first card first:

1. Off, or opacity 0: skipped.
2. Can it join the ones after it in one shader? See [fused](#fused-color-effects).
3. *When* and *Where* (`SharedFx`) are evaluated; at a strength of 0.002 or less the effect is skipped.
4. The effect gets its own time (cycles, offset, easing).
5. It draws its result.
6. The result is cut to the layer if *Shape only* is on, blended with its blend mode and opacity, and becomes the next layer.

Small shortcuts in step 6:

- `GpuFast.direct`: an effect that replaces its layer whole (*Replace*, opacity 100 %) hands its result on. Nothing is copied.
- An effect that draws nothing returns `Out.NONE`, and the layer stays the same object. Everything known about it stays valid.
- An effect may read past the frame (`SampleReach`). The ones before it then draw that part, too, if the layer has room.
- Under a moving camera an overlay is repeated in frame-sized tiles, at most 7 × 7, so it covers all the camera sees. Scenes with a
  ground, a sky or one subject grow in their own way instead (`SceneReach`), and borders are drawn once.
- `GpuEnding` (off): the shader itself cuts and blends (`GpuEffects.whole`). It was no faster on the phone measured.

## Fused color effects

`GpuFuse` turns up to 6 effects in a row into one shader. Instead of one picture per effect there is one for all.

What can join:

- Adjust, Hue cycle, Strobe, Invert flash, Posterize, Gradient map, Threshold, Curves;
- all generated effects that only recolor or mask a pixel;
- **Node effects** whose result depends only on the pixel itself (`NodeGpu.pixelOnly`): one stage, up to 160 operations, no
  Repeat, no blur, no Grab, no slices.

Conditions: blend mode Replace, Over, Multiply or Screen; no *When* / *Where*; no direction turned by hand; not inside a chain or with a
camera view. Strobe not with a color of its own or at random.

Nuances:

- Colors are not rounded to 8 bits between the effects. That is the "faint difference" of this way, and a more exact one.
- The effect's area is only kept if every Node effect in the run has *Shape only* on, since another can draw outside.
- Sources are put together, every name in them with the number of its effect behind it, and cached (256). Changing a value sets a uniform and compiles nothing.
- A combination the driver refused is remembered and drawn one by one from then on.

## Distances to the outline

Outlines, Neon sign, Shadow tendrils, Relight and the materials ask "how far is this pixel from the shape's edge". `GpuDistance` answers
with **jump flooding**: a few passes with halving steps.

- The result lies *beside* the picture, in a pack twice as wide: left the layer, right the distances. So one texture is
  enough for the effect's shader.
- Offsets are stored with 12 bits per axis in the color bytes, up to ±2047 px.
- It can count in straight lines, or in 8 directions as the CPU version does, so ported effects keep their look.
- `GpuFast.share`: recoloring effects do not move the outline. The next effect that asks uses the same search, with the new
  picture put beside it. After 3 such effects it is searched again, because each one thins a soft edge a little.

## Copies

| Way | For | State |
|---|---|---|
| `TintedCopies` | outlines and strong glows: up to 96 tinted copies in one shader (sizes 8, 32, 64, 96, because a loop is written out for its most) | on |
| `OnePass` | Glare: up to 5 turned and blurred streaks from one atlas, added in one shader | on |
| `MovedCopies` | motion blur, trail, afterimages, infinite zoom, reflection: up to 34 copies | off, saved nothing |

Both that are on round to 8 bits where the separate pictures did. Without that, faint light added several times came out different.

## Effects with several passes

`GpuChains` keeps effects like Gooey, Inflate, Snow-covered or Neon sign on the GPU. Its sheets are several layers wide: picture, masks
and numbers next to each other, plus a strip of 40 px for averages of the whole picture. Numbers go into the color bytes one
byte at a time (see [half floats](gpu.md#phone-nuances)).

`GpuPassesEdges` does Neon edges, Relight, Smoldering edges and the surface of the materials. The relief is blurred once
instead of reading about 100 distances per pixel.

**Not for every effect** (`GpuFast.older`): Gold, Gummy jelly, Frayed edges and Stencil graffiti keep the way before, at every
size, so that preview and export match. Anamorphic streaks do so under 700 px, as both ways give the same picture.

## Bones

`drawMesh` in `GpuEffects`:

1. `MeshCells` leaves out triangles that show nothing. `Spots` knows for a grid of 128 × 128 fields where the picture is clear, and
   answers for a box with four look-ups. A mesh costs by its triangles, not by the frame's size, and two thirds were empty.
2. If Bones is the **first** effect on an image, the mesh is drawn straight from the picture. The frame is not stopped and
   the picture is sampled once instead of twice.
3. After other effects, the layer is drawn on its own first and kept on the GPU, then the mesh is drawn from it.
4. Without Android 14 the layer is read back.

So **Bones first** is the fastest order. The weights of the mesh are kept between frames (`MeshWeights`) as long as the element stays in place.
A way through shader maps (`MeshMap`) exists but was slower; only Settings → Debug uses it.

## Effects that the CPU draws

A few effects read pixels in ways a shader cannot. The layer is read back, drawn on in Kotlin and uploaded.

- `GpuFast.reads`: a layer is read once per frame. The drawing that was read goes on as the GPU's own picture, so nothing is uploaded again.
- After reading, the layer is recorded again from its picture (`refill`), because [the draw emptied it](gpu.md#reading-back).

## Node effects

A graph is compiled to a plan of stages ([node-system.md](../node-system.md)). Extra ways when drawn:

- **Atlas**: pictures a stage reads are put into one sheet up to 8192 px. Do they not fit, each becomes a texture of its own
  (`GpuFast.textures`, Android 14+), otherwise the CPU draws that stage.
- **Kept pictures** are read where they are instead of being copied to the atlas.
- **Repeat**: stages that do not depend on the pass are drawn once for all passes.
- A stage that reads no picture still draws a black one under it; Android would leave out a shader without a picture.
- A stage the driver refuses goes to the CPU alone, the rest of the graph stays on the GPU.

## Areas

With `GpuFast.areas` each layer knows the box with something in it.

- Drawing, blending and keeping are clipped to that box, with a margin of 4 px.
- A blur grows it by `4 · (0.57735 · r + 0.5) + 4` px: as far as Android's blur reaches at most.
- Effects that draw into the clear parts (*far*) or repeat the edge drop the box: then it is the whole layer.
- A kept layer is only cropped if that makes it at least a quarter smaller. An empty one becomes a single pixel.
- Two layers are blended in the union of both boxes. Blend modes that change clear pixels are not clipped.
