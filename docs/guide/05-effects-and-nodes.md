# 5 · Effects & nodes

[← Placing & motion](04-placing-and-motion.md) · [Guide](README.md) · Next: [Reuse →](06-reuse.md)

![Effects overview](img/overview-fx.png)

## Step 1: add an effect

<img src="screens/fx-add.jpg" width="320">

1. Select the element and open the **Effects** tab.
2. Tap **+ Effect**. The picker shows every effect as a live preview on your own sticker:
   - **search** at the top,
   - **categories** (All, Color, Style, Edge, Light, Warp, Glitch, In/Out),
   - **group icons** on the left to jump to a group,
   - **Blend** in the top bar: the blend mode new effects get.
3. **Tap** an effect to try it on the element; tap the tried one again or **✓** to keep it.
   **Hold** it to see all its variants in place of the effects (your saved ones first): tap to try, tap again to keep. **Back** at the
   left of the row over them, or a swipe to the right, returns to the list where it was.
   The button with the two arrows in that row lists **all variants among the effects**, each in the category it belongs in.
   With **Test mode** (in the menu's top bar) the settings of the tried one show too: under the preview, beside it or in the menu itself, right of its
   list and of its variants, so that the preview stays whole. The button in their title goes from one place to the next; Settings › Layout has them as well.

The icons in the picker's top bar switch between **Effects**, **Decals** (drawn on or
around the element), **Backgrounds**, **Screen space** (fixed on the screen, camera moves don't
affect them), **Borders** and, for text, **Text effects**. In Decals, Backgrounds, Screen space and
Borders a tap tries the item; tap it again or **✓** to keep it. The grid button opens a bar over
the header that sets the tiles per row, with a small picture of the grid.

## Step 2: adjust the stack

<img src="screens/fx.jpg" width="320">

Effects stack like layers: **number 1 is applied first**, the top card last.

On each effect card:

- **Name**: tap to fold the card, hold to fold all. The drag handle on the left reorders.
  Drag it onto a row of the mini hierarchy instead: the row lights up, and when you let go the
  effect **moves to that element** (its links and keyframes go with it).
- **Blend chip** (for example *Color ▾*): **tap = next blend mode**, **hold = menu of all modes**.
  On a **Panel**, the first effect that draws has nothing below it inside the element, so its
  chip is outlined in orange and reads *Scene: Normal ▾*: it sets how the whole Panel blends
  over the elements below it (the same as Element › Blend mode).
  In the menu a small dot marks the mode that was set when you opened it.
- **↑ ↓**: move it in the stack (hold: all the way to the top / bottom).
- **Animated preview** (left in the header): the effect with its current settings, playing 9 frames of the loop. A tap shows it bigger,
  with the number of frames (1 to 36) and *Only this effect* (off: with the element's other effects).
- **…**: a small window with copy, paste, duplicate, link, pack, favorite, delete, the variant and what was copied last (*Show all* opens the
  rest of the clipboard). Drag its bar to move it, tap beside it to close it; the
  button at its top right opens the whole panel. **Holding …** opens the whole panel directly.
- What the cards show is set in the **…** of the whole list › *Shown on the effect bars*, by their icons and colors.
- **Switch**: turn it off without deleting it.
- **Tabs** inside the card (**Look**, **Mix · Color**, **Motion · Place**): groups of settings,
  one shown at a time. *Mix* holds the opacity, *Shape only* (keep the effect inside the
  element's shape) and *Camera static*; *Place* holds where the effect sits.

<img src="screens/fx-blend.jpg" width="300"> <img src="screens/fx-menu.jpg" width="300">

Every effect that draws lines (most decals, scenes, overlays, memes and the doodle-like effects, about 370 in all)
ends its *Look* settings with **Line thickness** (0.2× to 4×, 1× = as before) and **Line softness**
(0 = crisp, up to a blurred glow). Both are plain sliders, so they can be animated or driven like any other.

**Variants.** Many effects are families: the variant button on the effect shows its variants as pictures, and
**Save as a variant** adds your own settings to them.

**Where and When.** Under *Motion · Place*, every effect can be limited to a place (edge, middle, one side, bright or dark
parts, one color, around a point) and to moments of the loop (once, bursts, double beat, random, 8 steps). Effects that draw
something of their own can also take a **Gradient** in place of their colors
(*Mix · Color*).

**Directions** are arrows; the last choice is a free angle.

**Shapes and their grid.** The dots, hearts, stars, hexagons and tiles that patterns are made of (*Background*, *Pattern*, *Halftone*,
*LED panel*, *Dot matrix*, the halftone border) can be any shape: behind the shapes' icons are the buttons for *Particle shapes*,
*Particle trails* (the trail's outline) and *Another element* (the outline of another element as it looks at that moment, picked under *Other
element*). *Shape size* (*Dot size* in dot screens) is how big the shapes are, *Grid width* and *Grid height* how far apart they
are across and down: each on its own, a shape stays as it is when its cells get wider. In a *Background*, *Shapes stretch with the
grid* turns that off. A shape larger than its cell is cut off at the cell's edge there: make the grid larger as well.

**Modes.** What an effect is built of (the LEDs of *LED panel*, the dots of *Halftone*…) is picked by pictures. Where a mode needs
another element or a grab (*Mask*, *Grab write*, *Moved by*…), the mode is a list and what it uses is picked to its right.

**Mask.** The *Mask* effect (page *Special*) cuts what is drawn. *Mask source*: a layer, the children, everything below, a grab
pass, a buffer, a particle shape, a trail or another effect. *Mask target*: the whole layer, one effect, or all after it.

**Water, smoke & waves** (page *Fluid*) are worked out from one moment to the next. *Water surface* bends the element
like real water, *Waves* draws the water itself (as water, lines, stripes or glowing crests), *Flowing smoke* rises and curls
into eddies, *Black & white flow* makes stripes and spots that split and join. They run for a while before the loop
starts, so the loop has no seam. After a change of most settings they are worked out anew, which takes a moment.

With *Fills* › *The whole frame* they stand still in the frame, and *Moved by* lets elements move them: all, only their own
or only the others. The **Living water & smoke** backgrounds (Backgrounds › *Fluid*) always do: *Living water* gets waves and a
wake, *Stirred mist* parts and closes again, *Living stripes* are dragged along. *How strongly* sets how much; the source
*Nothing (only what moves)* leaves only the wake, *What moves* makes smoke trails. An element pushes by its picture's shape,
place, turn and size; its limbs moved by bones do not count.
*Stronger when faster* lets the wave grow with the speed of the movement (variants *Speed waves*, *The faster, the stronger*).

*Shape of the object* sends waves in the outline of what moves: they keep its shape while they run outward; *Waves in its shape / loop*
sets how many (variants *Shape waves*, *Shape echoes*, *Shape in the water*).

*Water glass* turns the element into moving glass, *Water over what's behind* (Backgrounds › *Fluid*) lies over the whole
scene below its element: both **bend** what is behind them, without showing it twice.
*Chromatic aberration* on them and on *Water surface* splits the colors where the water bends (0 = off).

The camera lenses (Lens & film › *Lens distortion*: *Liquid lens*, *Wide-angle lens*…) have *Chromatic aberration* and its colors too.
A depth effect (fog, focus…) placed after such a lens follows the bent picture.

**Copies** (Deform › *Crowds & formations*): *Copy formation* puts copies in a grid, ring, heart, star, spiral, wave and more. *Each one*
sets how they move, *One after the other* and *Delay* in which order, *Colors*, *Facing* and *Sizes* how they look; its 60 variants are
ready mixes. **Hide the original** on the effects with copies draws only the copies, without the element they are made of.

**Shape pattern and Line pattern** (Backgrounds › *Cute*) are backgrounds put together from settings. *Shape pattern*: a shape and a
second one (six basic ones as icons, any particle shape, trail or element) with faces, outline, shine and shadow; the grid (square, brick,
honeycomb, diamond, rings, spiral, scattered); and *Motion*, *Scaling*, *Rotation* and *Colors*, with *Timing* and *Delay* for who goes
first. *Line pattern* joins the places of the same grids: rows, nets, honeycomb, nearest ones, one long path, circuit…, straight, curved,
wavy or as a garland, with dashes, lights running along or lines that draw themselves, and any shape on the joints. Both always loop.
The backgrounds that were nothing but a shape on a grid (*Hearts*, *Stars*, *Ghosts*…) are now **variants** of *Shape pattern*; the
drawn ones (*Noodles*, *Layer cake*, *Googly eyes*…) stay backgrounds of their own on the same page.

*Light up changes* (on an element) and *Changes light up* (over the scene behind) let every pixel glow that has just changed, by
movement, bones, particles or color; *Afterglow* sets for how long, *Lit squares* draws it as a wall of pixels.

**One chosen element**: *Moved by*, *Bends* and *Watches* each offer *A chosen element*. Pick it under *Other element*: any element
or group, also one that is drawn after the effect or is hidden. A bent one is shown only bent unless *Show it only bent* is off.
**Panels** can be bent and watched too; water that bends a Panel is moved by all other elements, as a Panel itself stands still.
Particle systems can be bent and watched, but do not push water, mist or stripes.

Blend modes are grouped: *Normal* (Replace, Over, Behind), *Darken*, *Lighten*, *Contrast*,
*Difference* and *Color parts* (Color, Hue, Luminosity).

The **… panel** of an effect copies it, duplicates it, packs it into an FX Bundle, deletes it, or
links it. Its clipboard lists recently copied effects: paste one as new, paste over, or link.

Above the stack: **copy all effects**, **paste effects as new**, and **add a node system**.

### Effects that go by depth

The **Depth** page of the picker has effects that look at how far away things are: blur, fog, light
and shadow between the layers, looks for the distance, and movement in depth.

1. Select the **camera** and add one there: it then sees every layer's distance.
2. Set the distances in **Layers › Depth**: the layer spacing and each element's own depth count.
   The field of view can stay off.
3. Unsure what is near and what is far? Add **Depth view**: near is light, far is dark.

On a single element they work as if the element were round: nearest in its middle.

## Step 3: build your own effect with nodes

![Node editor overview](img/overview-nodes.png)

1. Tap the **node system** button above the stack (or **Edit nodes** on a Node effect).
2. The node editor opens under the preview. Tap **+** to add a node; nodes are grouped by kind
   (Input, Texture, Color, Math, Vector, Filter, Output, Layout). The **?** on each explains it.
3. Drag from an output dot (right side of a node) to an input dot (left side) to connect.
   Tap a wire to select it; **+** then inserts a node into that wire.
   **Diagonal** wires (the wire mode's **…**; new node effects start with them) run straight where the way is short, not too
   steep and free, and curve around cards otherwise. **Rounded** ones do the same between close sockets, level only for a short bit at each
   end (*Sloped: off* keeps them upright, with lanes to drag). Curved and straight ones are there too.
   The wire of a **vector** is as many thin lines side by side as it has values: two, three or four.
   A color that has its **alpha** in it has a thin gray line beside its wire: the tick at the *Alpha* output of a node (Element, Picture,
   Sample image, Color ramp…) puts the alpha into its color, without it the color is opaque.
   A picked wire's **…** (top right of the canvas, or its shape's menu in the bar) also makes a joint in it or a jump of it.
   All but the straight ones go round other nodes instead of behind them where there is a way.
4. While you drag a wire, the field it would go to is lit and named at the top left. Let go in the corner at the top right to
   add a node there, or on the smaller eye under it to preview the output. Values marked as **Input** (tap the value; then they are settings of the effect too) have a purple frame.
5. Whatever reaches the **Output** node is the effect's result.
6. Use the eye to preview any node's output, **…** for a small window with copy, paste, rename and delete (hold it, or tap the button
   at its top right, for all node actions (including saving as a
   prefab), and ✕ to close.

<img src="screens/nodes-add.jpg" width="320">

**Depth in your own effects:** the **Depth** node (Input) tells how far away each pixel is: 0 near, 1 far.
Put the Node effect on the **camera** and use Depth as the *Factor* of a Mix color to color the
distance, or *Out of focus* to blend between the picture and a blurred copy of it.
It works on **any element** too: *Of* chooses the whole scene, only the layers below, or the element as if
it were round. **Depth output** (Output) goes the other way: it draws into the depth without drawing
pixels, for example an invisible wall for the fog, or a relief on a flat sticker.

**Vectors** have 2 values (X, Y) unless you change it: card menu › *Numbers and vectors* › **Vec 2**, **Vec 3** or **Vec 4** (4 on
the nodes that work with a fourth value: Vector, Vector math, Mix vector, Separate XYZ). A color can go straight into a
vector: red, green and blue become X, Y and Z, and the alpha becomes W where the input is set to Vec 4. To pick or
reorder the values, put a **Swizzle** node in between.

**Depth shift** on the Output moves the element nearer or further. If the value differs from pixel to pixel, the element is cut
into layers for the camera, so a flat sticker gets real depth.

**Pictures from earlier frames:** a **Grab write** (effect or node) can give back this frame, the *last frame*
or *all previous frames*: *Picture of*. Show it with a Grab write set to *Get* or a Grab read node.

**Trails and paint that stays:** **Buffer read** gives what a **Buffer write** of the same name kept in the
frame before. Read it, make it a little fainter, put the element on top (**Alpha over**) and write it
again: the element leaves a trail, and the loop has no jump. While the finished version is being worked
out (the purple bar), the editor shows a first pass. **Run** on these nodes: **Limited** looks back only
**History** frames and is quick; **Whole loop** is for things that build up or fade very slowly.

The **Trail** node does the same in one step. **Displace** bends a picture by another one (heat haze,
water, shockwaves). **Element motion** and **Element info** tell an effect where the element is and how
it moves, for example to smear it only while it is fast.

**Gradient borders:** every border has a **Fill** setting: its own colors, or a gradient from its main to
its accent color (around, down, across, diagonal or from the center; the rainbow with **Rainbow colors**).
**Gradient flow** moves it.

All nodes: [node list](10-node-list.md). How the system works inside: [node-system.md](../node-system.md).

Next: [Reuse →](06-reuse.md)
