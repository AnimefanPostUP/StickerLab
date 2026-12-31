# 3 · Scene & layers

[← Editor tour](02-editor-tour.md) · [Guide](README.md) · Next: [Placing & motion →](04-placing-and-motion.md)

A project is a **scene**: several elements in a hierarchy, seen through a **camera**.

![Layers overview](img/overview-layers.png)

## Step 1: add an element

<img src="screens/layers-new-menu.jpg" width="280">

1. Open the **Layers** tab, view **Hierarchy**.
2. Tap **+ New** and pick what to add:
   - **Image** from Gallery / Files: another picture.
   - **Text** and **Shape** (rectangle, circle, star, heart…): drawn like an image.
   - **Texture**: a drawing of your own out of shapes, paths and painted layers, made in the Texture Editor. A Shape can be
     turned into one: *Element › Shape › Turn into a Texture*.
   - **Particle…**: a particle system from a preset (confetti, snow…).
   - **Panel**: a scene background that fills the frame (its look comes from effects, Effects tab › Backgrounds).
   - **Folder**: only organises; hiding or fading it affects its content.
   - **Empty**: an invisible handle with its own position and motion. Put elements inside it to
     move them together.
   - **FX Bundle**: a container of effects and motion that acts on its parent, its content or
     the elements below it (like an adjustment layer).
   - **Fake motion**: its content stays in place but *feels* motion: bones swing, trails and
     motion blur appear, particles are left behind. Its **Panning** is a steady drift: trails and particles stream out behind,
     bones bend back as in the wind.
   - **Fake time** / **Global time**: its content (or the whole scene) runs on its own time
     curve instead of the normal loop time.
   - **Force fields** (Attract, Push away, Swirl, Wind, Turbulence): move the particles and floppy bones near them.
     *Acts on* says which: *Particles*, *Bones* or *Both*. A particle system (Movement › Fields) and an element's bones
     (Bones › Force fields) each have *Scene force fields*: how much they feel them (0 = not at all).
   - **Collider** (Circle, Box, Ground, Container): an invisible shape. Particles *bounce* off it, *stick* to it or *vanish*
     at it; bones bend around it and swing back. *Acts on* chooses between particles and bones; a *Container* keeps
     things inside. It can move, and be a child of another element. With *Grid* physics the net goes along with the bones.

## Step 2: arrange the hierarchy

<img src="screens/editor.jpg" width="300"> <img src="screens/layers-row-menu.jpg" width="300">

Each row is one element. From left to right:

- **Drag handle**: drag the row to reorder it, or drop it onto another element to put it inside.
- **Fold arrow** (when it has children): show or hide its content.
- **Thumbnail, name, kind** and a short summary (for example *3 fx*, *1 motion*).
- **z+1 / z−1** at the name: its Z offset from its parent (only shown when it is not 0; also in the narrow hierarchy).
- **Pencil**: rename. **Eye**: hide / show. **↑ ↓**: move among its siblings.
- **⋮ menu**: rename, duplicate, *Create linked element* (a live copy that only has its own
  position), copy / paste effects, copy motion, delete.

**Parent and children.** Normally a parent draws first and its children on top of it. *Element › Order* changes that:

- **Draws**: *Before its children* or *After its children* (on top of all of them).
- **Its effects work on**: its *Own picture*, its *Children* (drawn into one picture first), or both *Together*.
  An Empty or a Folder has no picture: set it to *Children* and give it effects in the Effects tab.
- One effect can go its own way with its **Render anchor** (*Effects › Mix · Color*): *Auto* (as the element), *Own*, *Children*, *Together*.

**Nesting.** An element inside another one moves, turns, scales and fades with it. Moving an
element into another one keeps it where it is on screen.

**Several elements at once.** Tap the checklist button above the list (in the mini hierarchy: **…** › *Select several*), then the elements.
- The bar above the list shows or hides them, switches their effects or motions off and on, duplicates or deletes them.
- **Element** moves, turns and scales them: **Global** about the middle between them, **Local** each about itself. Dragging one
  on the preview takes the others along.
- **Effects** lists the effects they share, with the number of elements each is on (green: all of them). What you change on a card
  changes on all of them. With several of one effect on an element, the first ones belong together, then the second ones, counted from the top.
  *How they are matched* has the settings for that. A linked effect only counts while the one it follows is selected too.
- The **filter** on a card (also in its … window) shows that effect of each element on its own, under the element's name.

The top row is the **Camera**: the view that gets exported. It can have its own motion and
effects. Tap **View** on it to preview through the camera.

## Step 3: depth (optional)

<img src="screens/layers-depth.jpg" width="320">

Open **Layers › Depth**. Every element is a colored line: left = near, right = far. Drag a line to
set its depth. Beside the slider you choose how depth is shown; the slider sets how strong it is
(**None** keeps its value, so you can switch depth off and on again):

- **None**: the picture is flat, the slider is grayed out.
- **Depth**: far elements look smaller and move less with the camera. The slider is the camera's field of view in degrees.
- **Parallax**: every element keeps its size, only how far it moves depends on its depth. **Invert** turns that round:
  the further away, the more it moves.
- **Zero at**: the depth that keeps its size and moves exactly with the camera, a **Fixed** value or that of an element.

While **Depth** is open, the lower half of the preview shows the layers as **planes** seen from the
side, near on the left, far on the right:

- **Drag a layer** (or the dot under it) sideways to move it nearer or further away; tap one to select it.
- The **dashed frame** is the zero depth, where nothing changes size: drag its dot on top to move it.
- Drag **empty room** to turn the view; tap the angle in its bar to turn it back to 25°.
- The bar also puts the view beside the preview or closes it; **Planes** in the panel opens it again.

Panels sit at the very back, but they can have their own depth too (drag their line, or Element ›
Depth). Several panels at different depths make parallax layers: a far sky, nearer hills, close
bushes, each sliding by at its own speed when the camera moves. A panel always fills the frame.

## Step 4: timing curves

<img src="screens/layers-timeline.jpg" width="320">

Open **Layers › Timeline**. Fold out an element to see its curves over one loop: the speed
curves of its motions, animated effects and value curves. Tap a curve to edit it. Curves can be
copied, pasted and linked so several share one global curve.

The buttons above it go **one frame** back or on and **jump** further; how far (2, 5, 10, 25 frames or from marker to marker) is
picked beside them. The bones' timeline has them too.

## Debug view

**Layers › Debug** draws the frame step by step up to the selected element and shows roughly
how long each element takes to draw. Use it to find what makes a scene slow. The bar on top switches between:

- **Frame**: the frame drawn up to the selected element or effect, with times.
- **Path**: what draws what. **Wires** run from an effect (dot) to every layer and effect it makes draw once more (arrow), each effect in
  its own color; dashed = as it is at other moments (afterimages, trails). Tap a row to light up its wires. Copies are marked with ×.
- **Order**: every step in the order it is drawn, what it is blended onto, and the step from which it is in the frame.
- **Steps**: a row of pictures for each picture that is put together, with the blend mode on the arrows. Tap one to see it large in the
  preview, with its details and buttons to the element or effect.
- **Links**: how many things each element is the source or the target of; tap it for the list.

The button beside the bar sets which infos and buttons the lists show (blend mode, opacity, times, on / off, jump…).

Next: [Placing & motion →](04-placing-and-motion.md)
