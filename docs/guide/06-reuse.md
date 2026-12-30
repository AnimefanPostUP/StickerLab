# 6 · Reuse: prefabs, anchors, inputs

[← Effects & nodes](05-effects-and-nodes.md) · [Guide](README.md) · Next: [Export →](07-export.md)

The **Library** tab collects what a project uses and what you can reuse.

![Library & Output overview](img/overview-resources-output.png)

## Media

<img src="screens/resources-media.jpg" width="300">

The pictures used in the project, with their size and which image uses each. **Import picture**
adds one. Tap a picture to select the image that shows it. Only unused pictures can be removed.

## Anchors

<img src="screens/anchors.jpg" width="300">

Anchors are named points that motion and effects can turn around or start from.

1. Tap **On *element*** (an anchor that moves with the selected element) or **In frame**
   (fixed in the frame).
2. Tap the preview to place it.
3. Use it: every motion can pick an anchor as its pivot, and effects can pick one as their
   center. An anchor follows its element's move / scale / rotation (each can be switched off).

The switches show anchors on the preview and list them in the hierarchy under their element.

## Pins and globals

<img src="screens/inputs.jpg" width="300">

Both are in **Library › Globals**.

- **Pins** collect what you change often in one place: tap any value, then **Pin** in
  its property panel. They are marked 📌 in the other tabs.
- **Globals** are one value for many. Bind any number or text to one (tap the value › Pin ›
  pick the global) and all of them follow it. A *Curve* global can drive many value curves at
  once; a *Gradient* global colors many gradient effects and particle systems.
  A number stands between the two ends of its range; tap any of the fields to type. Its options (**?** explains them):
  **Free** (a drag changes it by a share of what it is, past the range too), the ◎ (a wheel a tenth as fast in the slider's place), **Range** (tap *Min* or *Max*,
  then − + ÷2 ×2 change it, **⇄** changes both; in decimals or whole numbers; or drag the two fields, halve, double and reset it) and **Snap** (only multiples of a step,
  also for the values that follow it).
  **…** has renaming, moving, deleting and what uses it.
  Pins have the same rows, and so has every value in its own panel (tap its number).
- At the top: **Search**, **Filter** (by kind, or globals that are not used) and **One row** (each as its name, slider and
  value only; tap a name for all of it, tap it again to close it).

## Prefabs

<img src="screens/prefabs.jpg" width="300">

Prefabs are saved pieces you can drop into any project. Their thumbnails play with **your own
sticker**. **Library › Prefabs** has a button for each kind; it opens that kind's menu:

| Kind | What happens when you pick one |
|---|---|
| **FX Bundles** | Effects and motion, added to the selected element (or the whole scene) |
| **Scenes** | Replaces the scene; your images fill its placeholders |
| **Groups & Empties** | Elements with their content, added at the selection |
| **Particles** | A particle system, added at the selection |
| **Backgrounds** | Restyles the selected background, or adds one at the bottom |
| **Node effects** | A node graph, added to the selected element |

In the menu, tap a prefab to **try** it in the scene (orange). Tap it again or ✓ to keep it, ✕ to go back to what you had. The search looks
through names, tags and descriptions, the star makes the one being tried a favorite. **Hold** a prefab of your own to rename it, describe it,
give it **tags** (each tag gets a page in the menu) or delete it; a ready-made one can be copied first.

**+ Save as prefab** stores the selected element with its content, or the whole scene. Images in it
become placeholders, so the prefab works with any image.

## Copy, paste and link anywhere

- **Values**: tap an underlined value › *Copy*, then *Paste* in another value's popup, or
  **link** it so it follows the first one (with a factor, offset, curve or range).
- **Effects**: the ⋮ of an effect copies it; *copy all* / *paste as new* sit above the stack.
- **Motion**: the ⋮ of a motion copies it; the row menu in Layers copies all motion.
- **Elements**: *Create linked element* in the row menu makes a live copy that only keeps its
  own position.

Each kind of thing (numbers, colors, texts, anchors, motions, effects, particles, curves) has its
own clipboard, so copying one never replaces another.

Next: [Export →](07-export.md)
