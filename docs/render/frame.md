# One frame, step by step

Part of the [render pipeline](../render-pipeline.md). This page follows `FrameRenderer` through one frame and names the
small decisions on the way. What happens inside an effect stack is on [its own page](effects.md).

## Contents

1. [Evaluate](#1-evaluate) · 2. [Which elements](#2-which-elements-are-drawn) · 3. [Order, copies and slices](#3-order-copies-and-slices) ·
4. [Bundles](#4-bundles) · 5. [Pieces](#5-pieces) · 6. [Room around the frame](#6-room-around-the-frame) ·
7. [Through the camera](#7-through-the-camera) · 8. [Screen space](#8-screen-space) · 9. [Depth picture](#9-depth-picture) ·
10. [Grabs](#10-grabs) · 11. [Camera effects](#11-camera-effects) · 12. [Buffers and Trail](#12-buffers-and-trail)

## 1. Evaluate

`SceneEval` answers "where is everything at time t". It is made once per moment, and a renderer remembers up to 256 of them:
trails, motion blur, afterimages and bones ask for other moments of the same loop.

- Only what is asked for is worked out: an element's state is made on the first `state(id)`.
- *Fake time* gives an element another local time. Such a moment is a `SceneEval` inside the first (`sub`).
- **Bones** need the whole loop, because they swing with what they felt before. `Jiggle` solves the steady state per
  harmonic from 48 samples, so there is no warm-up and no seam. The solution is shared by all threads for the last 16
  documents (`SharedWork`); without that, every worker solved the same bones again.
- **Grid physics** (`GridPhysics.settle`) simulates a net for up to 5 loops and stops once two loops are the same. The processor goes
  first. The graphics chip is tried only if that turned out to need more than about 0.8 s, and used if it is faster: a net is
  small for the chip, and each loop has to be waited for. Up to 400 nets are kept, so changing an effect does not simulate again.

## 2. Which elements are drawn

`drawScene` goes from back to front and leaves out:

- elements that only serve as a mask, and those hidden or not in *Solo* / *Focus*;
- with `GpuFast.cull`: elements at opacity 0, and elements that lie outside the frame **and** have only effects that cannot
  bring anything into it (colors, masks). Text effects, borders and screen effects always count as visible.

## 3. Order, copies and slices

Usually one element is one draw item. It becomes several when a camera with a field of view would show parts of it at
different depths (`NodeCopies`):

| Case | Items |
|---|---|
| A Repeat node whose passes have a depth of their own | one per pass |
| An effect that draws copies in depth (`CopyDepth`) | one per copy; copies scattered all over are gathered in 8 layers |
| A *Depth shift* that differs per pixel (`DepthSlices`) | up to 32 slices per picture, 64 for all passes of a Repeat node |

Details of the slices:

- The range of depths is found without drawing: the graph is evaluated on 20 × 20 points of a stand-in picture that has all
  brightnesses, colors and alphas. Pixels beyond the range still show, in the first or last slice.
- Cuts lie at multiples of a round step, so they stay where they are while an animated depth changes a little.
- Slices thinner than 0.01 are not worth it; ranges wider than 4 (−2 to 2) are not cut further.
- Over about 96 layers in a frame (`MOST_IN_FRAME`), elements get fewer slices, but at least 4.
- A slice also holds the solid pixels that lie just in front of it, so no gaps show when the slices move apart.
- With *among other elements*, slices are sorted into the scene by depth instead of staying at their element's place.
- What all slices of an element have in common is drawn once per frame (`SharedStarts`, see [caches](caches.md#shared-within-a-frame)).

## 4. Bundles

Two or more neighbors that have not changed for a while are drawn into **one** kept layer (`LayerHistory`, *Layer Pre Merging*).
They must have the *Normal* blend mode, except at the very bottom of the scene. There are no bundles while a depth picture is
needed, and the selected element is never in one. When an element counts as settled: [caches](caches.md#when-something-counts-as-settled).

## 5. Pieces

On the GPU a frame is only recorded at first; every layer needs memory once it is drawn. After about 384 MB of
recorded layers (`NodePool.PIECE_BYTES`) the scene so far is drawn into a picture, its layers are freed, and the rest goes on top.

- The check starts at 4 items if a camera view is in use, otherwise at 12.
- If a depth picture is drawn along, scene and depth are drawn side by side in one go (`drawnSoFar`).
- The scene is also cut where a **Grab write with "layers below"** needs what is under it.

## 6. Room around the frame

Effects can need picture from outside the frame. The layer then gets room on every side:

| What | How much |
|---|---|
| Blur, glow, shadow, outline… | `EffectReach`: worked out from the settings with the same factors the effect draws with |
| Warps, lenses, rolls | `SampleReach`: the effect is tried on a 64 px probe at 8 times of the loop. Under 2 % is ignored, the most is half a frame. Transitions are left out |
| Backgrounds under a moving camera | a quarter of the frame |
| Particles under a moving camera | what the camera shows, at most half a frame |
| Panels | the panel follows the camera; at most 2 frames, on the GPU what fits the largest layer |

- Room is rounded up to eighths of a frame. Otherwise every small change of a radius would make a layer of a new size and
  nothing kept would fit.
- It grows at once and shrinks only after a dozen frames that needed less.
- A layer is at most 4096 px wide on the GPU (`MAX_GPU_LAYER`). Copies of an element share one room, so that what they share fits.

## 7. Through the camera

Each finished layer is drawn once with the matrix of its depth, its opacity and its blend mode.

- *Depth* scales far things down and moves them less; *Parallax* only moves them less (or, inverted, more).
- Camera effects that only move the picture (Handheld, Crash zoom…) are part of the view (`CameraMoves`). They show what is outside
  the frame instead of an empty edge.
- **Particles without effects** are drawn straight through the camera, not into a layer first: that stays sharp when zoomed in.
- An element that **rolls** out on one side and in on the other is drawn twice, one frame width apart (`wrapX`).

## 8. Screen space

An effect set to *Screen space* works on what the camera shows. Its element is put through the camera first, into a
picture as large as the frame, and the effect runs on that (`drawOnScreen`).

- Every effect **above** a screen space effect is in screen space too; it can only work on what that one left.
- Unless set otherwise (`ScreenDefault`), lens effects and those that fill the frame anyway (snow, confetti…) are in screen space. On a
  Background it is every effect except patterns, warps and masks, which can be worked out for any place.
- A mask that cuts the frame's border cuts everything below it at that point.

## 9. Depth picture

If a camera effect or a Depth node asks for it, a second picture is drawn: each element filled with its distance, near dark and
far white. *Depth output* nodes draw into it. It uses the very layers of the frame. If those were emptied in between (see
[reading back](gpu.md#reading-back)), it is drawn once more.

## 10. Grabs

A **Grab write** gives a picture of its element to **Grab read** nodes.

1. If the element was drawn before it is read, its render node is simply used again: nothing is drawn twice.
2. If it comes later, is hidden or came out of a cache, it is drawn when it is asked for, up to the Grab write node.
3. If something was read back in between, the node of way 1 is empty. The frame is then recorded a second time without that
   shortcut, and the next 120 frames go without it at once (`GRABS_APART`).

A read can place the picture where it is in the frame, at its place at rest, or at its place now.

## 11. Camera effects

They run on the finished scene. The scene is drawn with extra room if they need it, by a renderer that is kept just for that. The
last effect's result *is* the frame (`GpuFast.flat`); before, it was copied once more. Camera trails and motion blur ask for the
whole scene at other moments ("ghosts").

## 12. Buffers and Trail

*Buffer write*, *Buffer read* and *Trail* carry pictures from frame to frame. A read gives what was written in the frame before, and
frame 0 gets it from the last frame of the loop. So the frames before are run first, from empty buffers:

- *Limited* (default): the last **History** frames (16 unless changed). A Trail then fades so that the oldest frame is down to 2 %.
- *Whole loop*: all of them.
- Only elements that write are drawn for it. A Buffer write on the camera needs the whole scene.
- A plain Trail runs no nodes once the frames it gets are drawn (`TrailStack`).
- The live preview does not wait: each frame reads what the one before it wrote until the passes are done. They start at the
  playhead and stop after an edit that changes the buffers. Moving nodes about does not count as one.
