# Texture Editor

The drawing of a **Texture** element: parametric primitives, vector paths and pixel layers in their own
hierarchy, with masks, effects on single parts and depth. Opened from **Element › Texture › Texture
Editor**, from **+ New › Texture**, or from a Shape with **Turn into a Texture**; it has its own full screen, its own undo and its own data. The scene gets a finished
picture.

## Using it

- **Parts** (the hierarchy): shapes, paths, pixel layers and groups, front first. The tiny hierarchy
  beside the other tabs: tap = pick, tap again = show / hide, hold = fold, drag to the right = move.
- **Tools**: Move (stretch, turn, snap to the middle), Points, Shape, Pen, Line (freehand → smooth
  path), Pick, Brush, Eraser, Blend (smudge, blur, sharpen), Fill, Gradient, Select (box, oval, lasso,
  wand). Painting with a shape selected makes a new pixel layer in front of it.
- One finger or a pen uses the tool, two fingers move and zoom; a tap with two = undo, three = redo.
- **Masks** are painted with the eraser (hide) and the brush (show), or made from a selected area.
  *Clip to the part below* and *Lock transparency* work as in other drawing apps.
- **Combine**: shapes and paths become one outline (join, cut out, overlap, exclude) and stay editable.
- **Convert** (Part tab): primitive → path → pixels, with or without its effects painted in.
- **Effects** on a part or a group. **Depth** per part; the view, its own movement (seamless in the
  loop) and the scene's camera shift the parts against each other.

A Shape turned into a Texture becomes the first part and looks the same in the scene. Changing the
canvas never moves the parts in the scene. *Back to the shape* drops the drawing.

## How it is drawn

Neighboring parts that stand still are drawn once into one kept picture. Parts with animated effects,
or at a depth while the view moves, are split from it and drawn for every moment. A drawing without
either is one picture for the whole loop. Part effects run on the CPU, even when the scene is drawn
on the GPU: many animated effects on large drawings cost frame rate in the preview.

## Modules

| Where | What | Knows about |
|---|---|---|
| `core/…/art/ArtModel.kt` | the data: `ArtDoc`, `ArtNode` (group, shape, path, pixels), masks, depth; saved inside `Element.art` | effects (`VisualMod`) as a value only |
| `core/…/art/ArtTree.kt` | the hierarchy: find, change, move, group, duplicate | model |
| `core/…/art/ArtMatrix.kt`, `ArtView.kt` | places and groups as matrices; the parallax shift of a depth | model |
| `core/…/art/ArtShapes.kt`, `ArtShapeOutlines.kt` | parametric primitives: values → outline, their settings | model |
| `core/…/art/ArtGeometry.kt`, `ArtCurves.kt`, `ArtFit.kt`, `ArtSvg.kt` | outlines: transform, bounds, rounding, freehand fit, point editing, SVG path text | model |
| `core/…/art/ArtOutlines.kt` | a part's outline, paints, box, and what lies under a finger | geometry |
| `core/…/art/ArtBrush.kt`, `ArtStroke.kt`, `ArtBlendMath.kt` | brushes and strokes on a bitmap (paint, erase, smudge, blur) | bitmaps |
| `core/…/art/ArtFill.kt`, `ArtSelection.kt` | bucket, gradient; selection masks (rectangle, lasso, wand) | bitmaps |
| `core/…/art/ArtPixelStore.kt` | pixel layers ↔ PNG text, decoded bitmaps kept | model |
| `core/…/art/ArtRenderer.kt` | an `ArtDoc` at a time → bitmap; keeps what does not change | all of the above |
| `core/…/art/ArtFx.kt` | **the only bridge to the effects**: a picture + its effects → a picture | `FrameRenderer` |
| `core/…/art/ArtPictures.kt` | **the only bridge to the scene**: `Element.art` → the element's picture | renderer |
| `core/…/art/ArtElements.kt` | plain Shape element ↔ drawing; a changed canvas keeps the element's look | `Element` |
| `app/…/ui/art/ArtStudio.kt` | the open drawing: state (`ArtUi.kt`), undo, the one worker thread | core `art` |
| `app/…/ui/art/ArtStudioParts.kt`, `…Paint.kt`, `…Vector.kt` | what it does: whole parts / pixels and areas / moving, shapes, paths | studio |
| `app/…/ui/art/TextureEditor.kt` | the screen; `ArtCanvas`, `ArtRail`, `ArtLayersPanel`, `ArtToolPanel`, `ArtPartPanel` (Part, Style), `ArtScenePanels` (Depth, Canvas) | studio, shared controls |
| `app/…/ui/art/ArtFxPanel.kt` | the Effects tab and menu, the only panel that knows the effects | effect menu |
| `app/…/ui/editor/TextureMenu.kt` | **where the editor meets it**: the button, opening, saving as one undo step | both |

The rest of the app touches the package in few places: `Element.art`, `SceneEval.state` (asks
`ArtPictures`), the layer key, `LoopPeriod`, and `TextureMenu.kt`.

Tests: `art/ArtRenderTest`, `ArtPaintTest`, `ArtGeometryTest`, and `ui/art/ArtStudioTest`, which also
draws the screens to `app/build/render-check/art-*.png`.
