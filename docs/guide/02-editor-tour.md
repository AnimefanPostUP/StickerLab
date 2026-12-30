# 2 · Editor tour

[← Getting started](01-getting-started.md) · [Guide](README.md) · Next: [Scene & layers →](03-scene-and-layers.md)

Tap a project on the home screen to open it in the editor.

![Editor overview](img/overview-editor.png)

## The three areas

1. **Top bar**: back to the home screen, undo / redo, export, settings.
2. **Preview**: the animation. Projects open paused. It draws exactly what the export will contain.
   Below it are **play / pause**, the **frame bar** (drag it to any frame) and the frame counter.
3. **Panel**: the tabs at the bottom. The selected element is edited here.

## Header (top bar)

| Button | Tap |
|---|---|
| ← | Back to the home screen. The project saves itself after every change. |
| ↶ ↷ | Undo / redo. Every change is one step. |
| 💾 | Save or share the animation as GIF, WebP or video, or the current frame as a picture (see [Export](07-export.md)). |
| ⚙ | Settings (the same as on the home screen). |

## View buttons (on the preview)

They are faint on purpose, so they do not burn into the screen.

**On the element itself:** while paused, the selected element has a box. Drag inside it to move, the round handle to turn,
a corner to scale evenly, a side to stretch.

**Left: transform tools.** *Free, Move, Rotate, Scale.* Tap one, then drag on the preview to
change the selected element. Tap the lit tool again to stop.

**Right: what the preview shows.** Several of them have the purple mark: hold them for a menu.

<img src="img/purple-hat.png" width="450">

| Button | Tap | Hold |
|---|---|---|
| Lock | Unlock the view to zoom and pan the preview; locked, it stays where it is (also after closing the app) | Fit the frame again |
| Eye | Tiles to show and hide the helpers (bones, anchors, paths, selection frame…) and the elements, one by one or with *Toggle all* | |
| Bolt | Performance mode: heavy effects are skipped in the preview (never in the export) | Performance mode, performance overlay, layer pre-merging, exact distortions |

<img src="screens/editor-eye-menu.jpg" width="230"> <img src="screens/editor-perf-menu.jpg" width="230">

The preview background (checker, chat colors, green, custom…) is in **Settings › Visual › Preview background** and only for viewing. The exported GIF stays transparent, or uses the
background set in the Output tab.

## The tabs (main navbar)

| Tab | What it is for |
|---|---|
| **Layers** | The scene: add, nest and order elements; depth; timeline; frame debugger. [Page 3](03-scene-and-layers.md) |
| **Element** | Position, size, rotation, opacity and the element's own settings (text, shape, particles…). [Page 4](04-placing-and-motion.md) |
| **Bones** | Only shown when the element has bones: floppy physics. [Page 4](04-placing-and-motion.md) |
| **Motion** | The motion stack of the selected element. [Page 4](04-placing-and-motion.md) |
| **Effects** | The effects of the element. [Page 5](05-effects-and-nodes.md) |
| **Library** | Media, anchors, globals and prefabs. [Page 6](06-reuse.md) |
| **Output** | Size, frames, frame rate, colors. [Page 7](07-export.md) |

**Landscape:** the preview is on the left, the panels on the right with the tabs at the screen's edge. Drag the thin line
between them for the width.

**Search** in the add menus finds words in any order, also in variants and descriptions.

On most tabs a **mini hierarchy** sits at the left edge of the panel: tap an entry to edit
that element without going back to Layers. The **focus** button beside the camera (here and in Layers) shows only the
selected element in the preview; the rows of the hidden ones get yellow stripes. The green **+** under it adds a new element.
The **…** beside it has everything else for the selected element, or for all that are selected together: cut, copy and paste
(beside the selected one or inside it, also into another project), duplicate, linked copy, put in a folder, copy and paste effects or
motion, forward and backward, select several, fold all, delete.

**Settings › Performance › Playback frames** makes the editor play and draw only every 2nd (÷2) or 4th (÷4) frame, at the
same speed. Exports always have every frame. The arrows at the top of the settings fold or unfold all groups.

Next: [Scene & layers →](03-scene-and-layers.md)
