# 4 · Placing & motion

[← Scene & layers](03-scene-and-layers.md) · [Guide](README.md) · Next: [Effects & nodes →](05-effects-and-nodes.md)

![Element, Motion & Bones overview](img/overview-element-motion.png)

## Step 1: place the element

<img src="screens/element.jpg" width="300">

1. Select the element (Layers, or the mini hierarchy at the left of the panel).
2. Open the **Element** tab. **Transform** has X / Y, scale, rotation; **Order** the Z offset, the depth and how it draws with its children; **Blending** the opacity and the blend mode.
3. Or use the **transform tools** on the preview (top left: Free, Move, Rotate, Scale) and drag.

The other foldouts depend on the kind of element: the picture of an image, the font of a text,
the settings of a particle system (count, life, emitter, speed, gravity, colors…), the anchor it
turns around.

## Particles

*+ New › Particle…* opens a menu with ready-made systems as pictures; the same menu opens from the **Browse** button of a
system and then replaces its settings. In the **Element** tab the icon bar on top has the
parts of its settings:

| Part | What is in it |
|---|---|
| **General** | blending, cutting at the frame |
| **Emission** | how many, where they are born (handles on the preview), direction and spread |
| **Visual** | shapes, color over life, fading, size |
| **Movement** | how far they fly (distance, or speed + lifetime and drag), gravity, noise (can be shown on the preview), force fields, spin |
| **Trail** | texture, color, opacity and blending of the trail |

- **Blending:** *Visual › Color* has both: how the particles blend over each other, and how the whole system blends over the scene.
- **Several particles in one system:** add more in *Visual › Shape*. Each has a **Share** in % and is made of one or more
  shapes that can be moved, turned and blended.
- **A shape or picture as the emitter:** *Emission › Emitter › Shape* or *Picture* (another element's). *Born* everywhere on it or
  on its outer skin; *Skin facing* leaves only the sides that face one way. A picture can sit where its element is
  (*On the picture*), let out more where it is bright or dark, and give the particles the colors of its pixels.
  *Direction › Direction space › Skin* lets them fly straight off it.
- **The die** beside a value makes it random per particle. Set the range and which values come more often.
- **Animated particles:** the shape menu also has spritesheets (fire, smoke, sparks, magic…).

## Animated stickers: spritesheets and GIFs

An image can play a **spritesheet**: one picture split into a grid of frames. Open the
**Element** tab and fold out **Spritesheet**:

- **Import GIF or spritesheet** picks a GIF, PNG or WebP. A GIF's frames are packed into a sheet
  for you, with the columns, rows and frame count already set.
- **Columns / Rows / Frames** for a sheet you drew yourself (Frames can be less than
  columns × rows when the last row is not full).
- **Plays per loop** fits the animation to the loop a whole number of times, so it always loops
  cleanly. **Frames per second** plays it at a fixed speed instead.
- **Fit the frame count** lets the loop have a few frames more, so every picture is shown equally long. Your own count and
  the length stay; the added frames are shown in brackets, for example *30 (+2)*.
- **Offset** starts it at another frame; **Ping-pong** plays it forward, then back.

Particles use it too: set a particle system's shape to **Image** and pick an image that has a
spritesheet. **Sheet frames** then chooses how each particle plays it: with the image's timing, once
over its life, a random still frame, or looping from its own start.

## The value popup: copy, paste, link

<img src="screens/value-popup.jpg" width="300">

**Tap an underlined value** (its label or number) to open its popup:

- the icons on top: **pin** it (into Library › Globals, so you find it quickly, see [Reuse](06-reuse.md)), **copy**, **paste** and
  **link** it to the last copied value, and the red arrow **resets** it (its default, no curve, no random),
- beside the ✕: whether it is **linked**, and to what. Tap it for the link's settings (factor, offset, curve, unlink),
- **Value**: slide it, or tap the number or a range end to type it. **Free** (a drag changes it by a share of what it is), **Range**
  (other ends for the slider), **Snap** (the slider goes in steps); **?** explains them all. The ◎ over the number puts a slow wheel in
  the slider's place,
- with **Range** on: − + ÷2 ×2 change the picked end: tap *Min* (green) or *Max* (yellow, picked at first), tap it again to type it. **⇄** changes both the same way, tapped once more both mirrored (+ widens, − narrows). A drag on a field begins sideways, then up and down count too. The red arrow is for the usual range, and
  in the fade **.0 / 1**: whether the ends go in decimals (0.1, 0.5) or whole numbers (1, 5),
- **.0 / 1** hanging on the number: whether the value takes decimals or only whole numbers, also from a curve, random values or a link,
- **Random** (switch): values between a lowest and a highest one over the loop take the slider's place; the die picks new ones. Draw a
  **Low** and a **High** curve to move those two over the loop, and pick a **Distribution**: which values come more often. The picture
  shows it all: the band between the two curves, darker where more values come. (A particle setting: every particle has its own value.)
- **Curve** (switch): animate the value over the loop. **Multiply** scales the slider's value, **Input** takes its place. With Random on
  too, Multiply scales the random values, and with Input they lie around the curve. What is switched off keeps its settings.
  The number at the slider shows what the curve makes of it right now: with Input in its place, with Multiply in brackets behind it.
  With a **Range** of its own, an Input curve runs from its minimum to its maximum.

Each of these is a box. The icons in its header choose what **the menus show** with the value's slider: the box icon all of it, those in
the brackets single parts (range, steps, the curves, distribution…). Yellow = shown there. Without the slider's own icon only the name and
the number are left in the menu. The same for the value of a node: it becomes an **Input**, and its parts show in the settings of the effect.

Numbers, colors, texts, anchors, motions and particle systems each have their own clipboard.

## Step 2: add motion

<img src="screens/motion.jpg" width="300"> <img src="screens/motion-add.jpg" width="300">

1. Open the **Motion** tab.
2. Choose what the motion moves in the dropdown: **Self**, **Self + children**, or another
   element (**→ name**).
3. Tap **+ Add motion**. Every motion plays as a live preview on your sticker. Browse the groups
   (Bounce, Swing, Jump, Path, Fly, Mood, Dance, Depth…), search, or use ★ favourites.
   **Tap** a motion to add it; **hold** it to only try it first (tap the tried one to keep it).
   The blue, orange and green icons at the top switch off what new motions may change: position, rotation or scale.
4. Add more motions: they are applied **from the top down**. Each one is **Additive** (a plus: on top
   of the ones above) or **Overwrite** (struck-out layers: replaces them). Tap that icon to switch, or use the switch in
   the motion's settings.
   The small preview on each card plays that motion alone; the switch turns it off and on.
   Its **…** opens a small window with copy, paste, link, additive or overwrite, favorite and delete; hold it for the whole panel.
5. Fold a motion out (the double arrow at the top folds all) to change its strength, timing and pivot. Each motion can turn around its
   own anchor.

### Motions in depth

The **Depth** group moves things nearer and further away. That is only seen through the camera's
field of view, so adding one turns it on (**Layers › Depth**) if it is off.

- On an element: **Depth float**, **Depth bounce**, **Depth shake**, **Fly in / out**, **Orbit in
  depth** and **Tunnel**. Orbit in depth circles its own place, or the element whose anchor you pick
  under *Pivot*: it passes behind it and in front of it.
- On the camera: **Layer wave** (the layers go in and out one after the other), **Unfold layers** and
  **Parallax sway**; also Depth float, bounce and shake, which move the whole scene.

*Children get its* **Move / Rotate / Scale** chooses which parts of the motion the children of
the element follow.

Every motion repeats a whole number of times per loop, so the GIF always loops seamlessly.

## Step 3: bones (floppy parts)

<img src="screens/bones.jpg" width="300"> <img src="screens/bone-screen.jpg" width="300">

Bones make parts of a sticker swing and react to motion (ears, antennas, tails, hair).

1. Add them as a motion: **Motion › + Add motion › Bones**. A **Bones** tab appears.
2. In the **Bones** tab set the global feel: **floppiness**, **stiffness**, **springiness**,
   **smooth** skin, angle limits (on for new bones), painted weights on / off. The bone list is below:
   connected bones are joined by wires and stand one after the other. Where bones branch off, each strand gets a letter
   (*Bone A1, A2 … B1*). **Hold** a bone in the list to pick several and rename them at once; they keep their numbers.
   Two opacity sliders set how strongly the bones (and those not selected) are drawn over the preview;
   the highlight of a selected bone fades only half as much.
3. Tap **Edit bones** for the **Bone Editor**:
   - the top half shows the element with a test motion and live physics,
   - the bottom half is where you edit,
   - the tools are at the left: **Animate** on top (keyframes, see below), then in a color per group
     **Bones** (green + / red − joints) and **Wire** (cut, connect), **Brush** (paint values) and **Tune** (set them),
     **Area**, **Cuts** and **Weight** (paint which bone moves which part), **Grid** (Grid physics),
   - at the right are the picked tool's options and its sliders. The button at a slider switches its value off and on again;
     with the **Brush** it says whether that value is painted,
   - its menu has a **bones opacity** of its own,
   - **✓** at the top right finishes.

**Parts that are less soft (Area).** Pick **Area** and draw around a part, for example a head. Each area has a
color in the list and its own floppiness, stiffness, springiness, angle limit and **Blend** (how softly it goes over into the
rest). **New**, **Add** and **Remove** say what the next line does. The line becomes a smooth curve: with **New** on and one area picked,
drag its points, and the two handles of the point touched last. **Smooth** makes that point round (a dot), **Sharp** a corner (a square)
whose two handles move separately; **All alike** gives every point of the area the same.

A new area changes nothing yet: all its sliders are off. The button of a slider, or moving it, switches it on; **Rigid** makes the area
one stiff piece. What is off is gray and leaves bones and Grid physics as they are, and the same goes for the sliders of a bone.

**Lassos with points.** Every lasso (areas, picking bones, Brush, Weight) can be drawn in one go (**Free**) or with **Points**: tap to set
them one by one, drag one to move it, **Undo** takes the last one back. A tap on the first point (green) or **Close** finishes it. An area made
this way has exactly these points and straight sides; its handles bend them. While **Points** is on, a tap sets a point instead of
picking: pick areas and bones in the list, or switch to **Free**.

**Firm edge.** An area's **Edge** slider says how strongly its outline holds together: what bends it no longer dents it, the outline
stays round and the inside follows.

**Grid physics.** Pick **Grid** (or the **Grid** switch of the Bones tab). The picture becomes a net of points that
the bones hold: it bounces, squishes and holds together like skin. The net is drawn over the picture and shows
every value where it works, in the colors of the sliders: thick blue lines are solid, the pink outline is the edge, a big red dot falls
far behind, a wide yellow ring around it swings for long, and a glow lies around the bones that get turned. While you drag a slider, its
part stands out. **Tune** and **Area** show the net too, with what a bone or an area changes.
- **Solid** – how strongly the points hold on to each other: low like jelly, high like rubber. An area can have more or less of it (**Motion › Solid**), and its **Rigid** counts too.
- **Jiggle** (of an area, **Motion**) – makes the inside of the area loose and springy like jelly: nothing at its edge, the most in its middle.
- **Edge** – the same for the picture's outline only, like a firm skin around a soft inside. It shows once it is well above **Solid**.
- **Squish** – how far it gets behind its bones. **Bounce** – how long it goes on swinging.
- **Bones** – how much the swinging picture turns the bones. Bones with keyframes are never turned by it; they only move the net.
- **Coarse / Medium / Fine** – how many points; more take longer to work out.

These sliders are for all bones. In **Tune**, each bone has the same five for itself in the lower rows (while Grid is on):
they are added to those of the Grid tool, so +20% is more than the others and -20% less. At 0 (switched off) the bone does as all do.

The **?** at the sliders explains them too.

Unlock the bones and drag the physics handle to feel it. Cuts part the net.

**Gaps.** With **Cut at gaps** a bone only moves what it reaches through the picture, not a part across a see-through gap.

**Cuts.** Pick **Cuts** and draw a line over the picture, for example between two legs that touch. It acts like a see-through gap:
bones do not reach across it, the weight brush stops there, and the two sides come apart when they move. At rest nothing shows.
Start or end the line outside the picture to cut right through; an end inside the picture holds together. A line drawn back to
its start cuts a piece out. **Free** / **Straight** say how the next one is drawn; tap a cut to pick it, the bin in the list heals
it. With painted weights on, a new cut also changes the weights once; healing it does not bring them back, undo does.

**Weightless bones.** A weightless bone only joins other bones: they move with it, but it carries nothing of the picture itself.
Switch it on with **Weightless** in **Tune** (also for several picked bones), or in the bone list of the Bones tab. It is drawn as a
thin line. With painted weights its share goes to the other bones; switched off again it starts empty (*Weigh new* or paint it).

**Several at once.** Hold a bone or area, or tap the checklist button at the top. The sliders then set all picked ones.
Keep holding and drag along connected bones to pick the whole chain.
**Tune** has more ways to pick bones:
- **Lasso**: draw around them, as a new choice, added to it or taken off it. **Joint** picks bones with at least one joint inside, **Bone** only those with both.
- **To tip / To body**: on from the picked bones to the tip (always the straightest way) or back toward the body. **Stop at branch** makes it stop where bones branch off.
- **Invert**: all the others. **Rename**: names the picked bones, keeping their numbers.

**Spread.** With **Spread** on in **Tune**, the bones joined to the picked one change too, less and less with every joint. The **Distance** slider under it
says how many joints far; at 2 it is half as much for the next bone and a quarter for the one after.

**Weight brush.** *Brush falloff* chooses how the brush fades to its rim; *Alpha* stops it at transparent places.
A second finger moves the view and takes back the stroke it began with.

**Animate bones (keyframes).** In the Bone Editor pick **Animate** (or tap **Animate bones** in the Bones tab).
The split view makes room for a timeline under the bone view and the bone system shows its animated pose at the playhead.
- Tap a bone to pick it. Press **● Record**, then grab a bone and move it: every bone that moves gets a keyframe at the
  playhead (a red frame shows that recording is on; bones can only be grabbed while recording). The first keyframe of a
  bone brings a rest pose key at the start with it.
- **Move** tools (at the right): **Locked** (the bone keeps its length and turns about its root), **Free** (the tip follows
  the finger: it turns and stretches), **Spread** (the bone keeps its length; it and the bones it hangs on turn in equal shares).
- **Rest pose** puts every animated bone back to rest at the playhead (as a keyframe). The **Turn** and **Stretch**
  sliders set the picked bone's values at the playhead exactly.
- Timeline: ▶ plays, ⏮ ⏭ jump from key to key, **+** keys the picked bone at the playhead, the bin deletes the picked
  key. Tap a diamond to pick it, drag it to move it in time. For the picked key choose how the movement is blended on its
  **left ◀** and **right ▶** side: **Bezier** (smooth), **Linear** (straight) or **Constant** (no blending: the value jumps).
- **Loop** (on by default): the last keyframe blends smoothly into the first one, so the loop has no jump. Off: the bone
  holds its first / last keyframe.
- The curves show up in Layers › Timeline under the element (**Bone › name**); tap one to open it here.
  Keyframes work on top of the floppy physics, and the Bones effect has to be on.

The time marks of the timeline (the flags under the ruler) are called **markers**; they only mark moments of the loop.

**Force fields** (Bones tab › Force fields) pull the floppy bones toward a place, push them away, swirl them or
blow them along. Add a field, pick its kind, set strength, reach and falloff, and **Place** it by tapping the
preview (cyan marks). Particles have the same fields: Particles › Movement › Fields.
Force fields and Colliders of the hierarchy act on bones too, if *Acts on* says so (see [Scene and layers](03-scene-and-layers.md)).

Other elements can hang on a bone: in Layers › Bones, drop an element onto a bone.

Next: [Effects & nodes →](05-effects-and-nodes.md)
