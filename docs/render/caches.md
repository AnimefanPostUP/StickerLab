# What is kept, and when

Part of the [render pipeline](../render-pipeline.md). Every cache with its key, limits and exceptions.

## Overview

| Cache | Holds | Lives | Limit |
|---|---|---|---|
| Frame cache (`EditorViewModel`) | finished preview frames | per document, the last 4 before it too | a quarter of *Cache memory*, 1000 frames |
| `LayerCache` | element layers, starts of stacks, bundles | all threads | three quarters of *Cache memory* and of the free memory, 600 layers |
| `SharedStarts` | what slices and copies share | one frame | one per element |
| `GpuDistance.Searches` | distances to outlines | one frame | 3 effects |
| `SharedWork` | bones, keys | all threads | 16 documents |
| `SceneEval` | where everything is | one renderer | 256 moments |
| `NodePlans` | compiled graphs | all threads | 128 |
| `ShaderPool` | compiled shaders | one thread | 160 |
| `ScratchPool` | arrays for CPU effects | all threads | 96 MB |
| `GridPhysics` | simulated nets | all threads | 400 |
| `ImageCache` | pictures scaled and keyed | one renderer's owner | least recently used go |

## Frames in the preview

- All frames of a loop are kept if they fit, otherwise a window ahead of the playhead.
- Output settings that do not change the picture (export size, colors, dithering, quality…) keep every frame.
- **Undo** shows at once: the frames of the last 4 documents stay, as far as memory allows. Documents without a single frame, as a dragged
  slider leaves many, are not kept.
- **After an edit** (`FrameReuse`) frames in which the changed element is not seen, before or after, are taken over. This needs proof, so
  it is off with links, Fake time or Fake motion, Buffers, Grab reads, camera depth effects, or if the camera's zero depth is
  on a changed element.
- If the scene repeats (`LoopPeriod`), a frame is put in at every place where it shows.

## The key of a layer

A layer may be used again only if it would come out the same. `ElementKeys` makes a 128 bit hash of the element's text, plus:

- size, room and how it is drawn (`GpuFast.keyMark`: approximate ways give other pixels);
- the time, unless the element does not change (or not within its period);
- the place, if an effect lays itself out by it;
- the pictures used, the grabs it reads, and the camera view for effects that look at it (`EffectNeeds.VIEW`).

**Not** part of it: opacity, blend mode, order in the scene, name. They only matter when the layer is put into the frame, so
changing them draws no effect again. Parents and anchors count only by where they put the element.

`EffectNeeds` lists the 18 effects that look at the element's motion (motion blur, trails, bones…) and those that look at the camera's
view. A test draws every effect to find both lists.

## When a layer is kept

1. Asked for the **first** time: noted and drawn, not kept. Most layers are needed once, since the finished frame is kept anyway.
   Keeping them all cost a stop in every frame and filled the memory.
2. Asked for the **second** time: kept. The last 4096 keys are remembered for that.
3. Layers of a **repeating** element are kept at once, as they are certain to be needed again.
4. While being edited (0.4 s after a change) nothing of the element is kept.

The start of a stack that never changes (`GpuFast.still`) is kept if the frame before asked for it at the same place, too. Not while the
element is being edited, and not with the RAM saver.

## What goes first

- The budget is ¾ of what is free above Android's own limit, minus 384 MB; at least 32 MB and at most the setting. It is checked every 2 s.
- Least recently used first. Starts of the element being edited go last.
- Layers a frame is using are pinned: they can be dropped from the cache but are freed after the frame.
- If one frame alone needs more than the budget (many slices), the rest of it is drawn without keeping.
- Deleted elements, and elements that lost an effect, are let go of at once. Hidden ones stay.
- Android's memory warnings take the cache down to ¾, ½ or nothing. In the background all goes.
- During an **export** the preview's layers are dropped, and the export may keep 192 MB of its own.
- **RAM saver**: layers that draw in under 2 ms are not kept, and those that save the least time per byte go first.

## When something counts as settled

`LayerHistory` notes each change of an element:

| Time since the last change | What happens |
|---|---|
| under 0.4 s | active: drawn in full, nothing kept |
| up to 1 s | kept on its own |
| from 1 s | may be bundled with its neighbors |
| up to 6 s | the wait for elements that change often. Edits count half after 10 s |

An element drawn for the **first** time counts as just changed. That matters for measurements: a benchmark has to wait longer than 0.4 s
before it sees what the editor keeps.

## What does not change within the loop

`LoopPeriod` knows for every effect type whether it stands still (`TIMELESS`) or repeats (`LOOPING`), with the settings that
was checked with. `LoopProbeTest` draws every effect to prove it.

- An element's period is the common one of its effects, motions and curves. It counts only if the frame count divides: 30 frames
  with 3 repeats draw 10; 40 frames with 3 repeats draw 40.
- A scene that repeats draws only its first period, in the preview and in exports.
- None of it with links, live values, Fake time or Fake motion: then nothing is certain.

## Shared within a frame

`SharedStarts`: slices and copies of an element differ only from the effect that cuts them on. The effects before that are drawn once.

- The first time it is a layer of the frame. If a draw in between emptied it, it is drawn again and stays as a picture.
- A start with more room fits smaller copies.
- One per element, gone after the last copy.
