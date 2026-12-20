# 6 · Reuse: prefabs, anchors, inputs

[← Effects & nodes](05-effects-and-nodes.md) · [Guide](README.md) · Next: [Export →](07-export.md)

The **Resources** tab collects what a project uses and what you can reuse.

![Resources & Output overview](img/overview-resources-output.png)

## Media

<img src="screens/resources-media.jpg" width="300">

The pictures used in the project, with their size and which sticker uses each. **Import picture**
adds one. Tap a picture to select the sticker that shows it. Only unused pictures can be removed.

## Anchors

<img src="screens/anchors.jpg" width="300">

Anchors are named points that motion and effects can turn around or start from.

1. Tap **On *element*** (an anchor that moves with the selected element) or **In frame**
   (fixed in the frame).
2. Tap the preview to place it.
3. Use it: every motion can pick an anchor as its pivot, and effects can pick one as their
   center. An anchor follows its element's move / scale / rotation (each can be switched off).

The switches show anchors on the preview and list them in the hierarchy under their element.

## Inputs and variables

<img src="screens/inputs.jpg" width="300">

- **Input fields** collect the values you change often in one place: tap any value, then
  **Input** in its popup. Input fields are marked ✎ in the other tabs.
- **Variables** are global inputs. Bind any number or text to one (tap the value › Input field ›
  pick the variable) and all of them follow it. A *Curve* variable can drive many value curves at
  once; a *Gradient* variable colors many gradient effects and particle systems. Values that
  follow a variable are marked 🌐.

## Prefabs

<img src="screens/prefabs.jpg" width="300">

Prefabs are saved pieces you can drop into any project. Their thumbnails play with **your own
sticker**. The icon row switches between:

| Kind | What happens when you pick one |
|---|---|
| **FX Bundles** | Effects and motion, added to the selected element (or the whole scene) |
| **Scenes** | Replaces the scene; your stickers fill its placeholders |
| **Groups & Empties** | Elements with their content, added at the selection |
| **Particles** | A particle system, added at the selection |
| **Backgrounds** | Restyles the selected background, or adds one at the bottom |
| **Node effects** | A node graph, added to the selected element |

**+ Save** stores the selected element with its content, or the whole scene. Stickers in it
become placeholders, so the prefab works with any sticker.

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
