# Node editor UI: prompts for Google Stitch

The Node effect's editor as it is built now (`ui/editor/NodeEditor.kt`, `NodeCards.kt`,
`NodeIcons.kt`, the sliders in `ui/common/CompactControls.kt`), written as prompts for Google
Stitch. Paste **Prompt 1** first to get the main screen, then the others one at a time as
follow-ups in the same project. The last section lists the real sizes and names, so a design
changed in Stitch can be carried back into the code.

The app uses Material 3 with dynamic color (Material You): the accent follows the phone's
wallpaper. The prompts use a violet accent and a dark theme as stand-ins.

---

## Prompt 1: the editor with the node panel open

```
Design a mobile screen (Android, Material 3, dark theme, accent violet #B69DF8) for a sticker
animation app called StickerLab. The user is editing a custom "Node effect": a node graph like
Blender's shader nodes, made for touch.

Layout, top to bottom:
- Top ~42%: the live preview. A dark checkerboard canvas with one sticker in the middle (a cute
  orange cartoon blob with a face) shimmering with violet, pink and yellow noise colors. Small
  timeline scrubber under it.
- Bottom ~58%: the node editor, a panel that slides up from the bottom, rounded top corners
  (16dp), elevated, surface color.

Node panel:
1. Toolbar row, 44dp high: the title "Nodes" on the left (15sp, medium). On the right, a row of
   small icon buttons (38dp touch, 20dp icons, grey; the active ones in the accent color): Add (+),
   Duplicate, Delete (red), Mute (block icon), Preview (eye), Expose (push pin), Save as prefab
   (bookmark plus), Fit all (fit screen), Close (X).
2. Status line, 11sp: "Previewing Noise texture › Fac alone (tap the output again or the eye:
   back to the Output and the scene)" in the tertiary color. When something is wrong, the line is
   red and says what (e.g. "Math: Value must be the same everywhere").
3. The canvas: an almost black background with a fine dot grid (dots every 24dp). On it, node
   cards linked by wires.

Node card (176dp wide, rounded 8dp, surface-container-high, 1dp outline; the selected one has a
2dp accent outline and a bigger shadow):
- Header 28dp in the category color with white text: a small collapse arrow "▾", the node's
  name (12sp, medium), on the right an eye when this node is being previewed.
- Optional setting rows (28dp each): dropdown chips like "Linear ▾" or "Mix ▾", a checkbox row
  "☐ Clamp", or a stepper "Detail − 3 +".
- Output rows (24dp each): the name right-aligned ("Fac", "Color"), with a socket dot on the
  card's right edge.
- Input rows (24dp each), socket dot on the left edge. An unlinked number input shows a mini
  slider (19dp high, rounded 4dp) with the name on the left and the value on the right,
  underlined. The track illustrates the value, like the app's effect sliders: a hue rainbow for
  Hue, a grey-to-red ramp for Saturation, a checkerboard-to-black ramp for Factor, a black-to-red
  ramp for Red, a wedge for Scale. The part from zero to the value is bright, the rest dimmed, and
  a slim white bar marks the value. A colour input shows a small colour swatch (34×16dp). A vector
  input shows two small sliders "x" and "y". A linked input shows only its name. A small accent
  dot left of an input means the value is also shown in the effect's settings.
- Socket dots: 11dp circles with a thin dark outline, colored by type: grey (number), violet
  (vector), yellow (color), teal (image). The previewed output has a white ring around its dot.

Category header colors: Input #B0413E, Texture #C97B2E, Color #B8A12C, Converter #3E7CB0,
Vector #6C4FB8, Filter #2E8F86, Output #5A5A5A.

Show this graph, left to right:
- "Element" (Input), outputs Image, Color, Alpha.
- "Noise texture" (Texture) below it: inputs Vector · Object, Scale 2.50, Roughness 0.50,
  Lacunarity 2.00, Distortion 0.00; settings Detail 3, Loops 1; outputs Fac, Color.
- "Color ramp" (Color): a gradient bar of violet, pink and yellow with stop ticks; input Factor
  (linked); outputs Color, Alpha.
- "Mix color" (Color): setting "Overlay ▾"; inputs Factor slider 0.75, A (linked), B (linked);
  output Color.
- "Output" (grey header): inputs Color (linked), Alpha slider 1.00.
- A small "Preview" node (112dp wide, green header #3F9A5A, white eye button in the header) next
  to the Noise texture's Fac output, linked from it.
Wires: smooth horizontal S-curves (Bezier, leaving and entering sideways), 2.5dp, in the color
of the output's type, with a soft dark shadow. A wire into a socket of another type fades from
one color to the other.
```

## Prompt 2: the Add node menu

```
Same app, same dark theme. Design the "Add node" dialog that opens over the node editor
(rounded 16dp, max 560dp high, 12dp padding).

- Title "Add node" (16sp, medium).
- A full-width outlined search field "Search nodes".
- A horizontally scrolling row of category chips (12sp, rounded 12dp): Input, Texture, Color,
  Converter, Vector, Filter, Output, Layout. The chosen one is filled in its category color with
  white text (Texture #C97B2E chosen); the others are grey.
- A grid of node tiles in two columns, 8dp gaps. Each tile is 62dp high, rounded 10dp,
  surface-container-high, 1dp border in the category color at 70%, with a 6dp header strip in the
  category color along the top. Inside, left to right: a 30dp rounded-square badge (corner 28%
  of its size) filled with a diagonal gradient of the node's own color (lighter at the top left),
  a white icon (62% of the badge), a thin dark border; the node's name (13sp, medium, up to two
  lines); a small "?" info button on the right.

Texture tiles with their badge icon and color:
Noise texture (grain dots, #C97B2E), Voronoi texture (hexagon, #D99A3A), Wave texture (waves,
#3D8FD6), Gradient texture (gradient square, #9A6FD0), Checker texture (4×4 grid, #6E6E6E), Brick
texture (brick grid, #B5523A), Magic texture (sparkles, #C04CC9), White noise (blur dots,
#8A8A8A), Sample image (eyedropper, #2EA8A0).

When the search has text, the chips hide and the tiles of every category that match are shown,
each with its category name under the node's name (10sp, grey).
```

## Prompt 3: a node card up close, and its sliders

```
Same app. A close-up of one node card from the node editor, at 2× zoom, on the dark dotted
canvas: "Hue / saturation / value" (Color category, header #B8A12C, white title, collapse arrow).

Rows:
- Output "Color" (right-aligned, yellow socket on the right edge).
- Input "Hue": a mini slider 19dp high, rounded 4dp. Track: a full hue rainbow (cyan, blue,
  magenta, red in the middle, yellow, green, cyan); the area outside the stretch from the neutral
  point to the value is dimmed with the surface color at 55%. A slim white bar with a dark
  outline marks the value. The label "Hue" sits on the left, the value "0.50" on the right,
  underlined (it can be tapped). Both have a soft halo in the surface color, so they stay
  readable on any track.
- Input "Saturation": the same slider with a grey-to-red track, value "1.30" in the accent color
  (changed from its default).
- Input "Value": a dark-grey-to-white track (exposure), value 1.00.
- Input "Factor": checkerboard under a transparent-to-black ramp, value 1.00, with a small accent
  dot left of the row (this value is also shown in the effect's settings).
- Input "Color" (linked): only the name, yellow socket on the left edge with a wire coming in.

Number sliders are lightly tinted by what they control: red-ish for strength (Factor, Amount),
blue for position, rotation and scale, violet for blending and alpha, amber for time (Loops,
Phase). Gestures (show as small annotations): drag sideways to scrub, double tap to reset, hold to
type a number, tap the value for the property popup.
```

## Prompt 4: the property popup of a node value

```
Same app. A bottom sheet (hover panel) that opens when the value of a node's slider is tapped:
"Star › Node effect › Noise texture: Scale".

- Header: that name (13sp), a close button.
- "Now: 2.50" in the accent color.
- A row: a number box "Value 2.50" and a "Reset" text button; under it, small grey text "Usual
  range: −10.00 … 10.00".
- A wrapping row of buttons, 34dp high: a filled tonal "Copy" button with a copy icon, then
  filter chips "∿ Curve", "✎ Input", "⇱ In effect" (selected, meaning: also shown in the effect's
  settings), "↔ Range".
- Below, a "Paste / link" section: a list of copied values with "Paste" and "Link" buttons, and
  "Not linked" in grey.
```

## Prompt 5: the Node effect in the Effects tab

```
Same app. The Effects tab of the editor, bottom panel, showing the settings card of a "Node
effect" on a sticker.

- Card header: the effect's name "Node effect", an on/off switch, a menu.
- A row: a filled tonal button "Edit nodes" (34dp high) and next to it "5 nodes · 4 links"
  (11sp, grey); under it in red when needed "1 to fix: …".
- The exposed values, as the app's standard effect sliders: one rounded box (10dp corners) per
  value, lightly tinted by kind, with a title row (11dp icon, label 10sp, the value right-aligned
  and underlined) over a 14dp illustrated track with a slim white handle bar. Show "Mix color:
  Factor" 0.70 (checkerboard-to-black track, violet tint) and "Wave texture: Scale" 0.60 (a
  widening wedge track, blue tint).
- A colour row "Color ramp" with swatches.
- A grey hint when nothing is exposed: "Values of the nodes can show here: select a node, then
  its pin (Expose)."
```

## Prompt 6: typing a number

```
Same app. A small dialog over the node editor (rounded 16dp, 16dp padding), opened by holding a
slider: the title "Scale" (15sp, medium), an outlined text field with "2.5" selected and the
number keyboard open below, and "Cancel" and "OK" text buttons on the right.
```

---

## Reference: what each part is in the code

| Part | Where | Sizes and rules |
|---|---|---|
| Panel | `NodeEditorPanel` | 58 % of the screen height, top corners 16dp, tonal elevation 4dp |
| Toolbar | `ToolButton` | row 44dp; buttons 38dp, icons 20dp; off = 30 % alpha, on = primary |
| Canvas | `NodeEditorPanel` | `surfaceContainerLowest`, dot grid every 24dp (dot 1.2dp, `outlineVariant` at 50 %), zoom 0.3–2× |
| Node card | `NodeCard`, `NodeLayout` | width 176dp (Reroute 84, Preview 112); header 28, setting row 28, socket row 24, foot 6; corners 8dp |
| Sockets | `NodeCard.socket` | 11dp dot in a 24dp touch target; previewed output: white 2dp ring, 17dp |
| Type colors | `typeColor` | number #A1A1A1, vector #7B6BE0, color #D9C83A, image #2EC4B6 |
| Category colors | `NodeCat` | Input #B0413E, Texture #C97B2E, Color #B8A12C, Converter #3E7CB0, Vector #6C4FB8, Filter #2E8F86, Output #5A5A5A, Layout #4A4A4A |
| Node icons | `nodeLook`, `NodeBadge` | one Material icon and color per node; badge 30dp, corners 28 %, gradient from 28 % white |
| Wires | `wireLine` | cubic curve, sideways handles ≥ 40dp; 2.5dp line over a 4.5dp shadow at 35 % black |
| Node slider | `NumField` | 19dp, corners 4dp; track by `nodeTrack`, tint by `sliderKindOf`; dimmed outside at 55 %; handle 1.5dp white over 3.5dp dark |
| Effect slider | `CompactSlider`, `FillSlider` | title row 16dp, track 14dp in a 28dp row, corners 10dp |
| Add menu | `AddNodeDialog`, `AddNodeBox` | two columns, tiles 62dp, header strip 6dp, gaps 8dp |
| Number entry | `NumberEntryDialog` | keyboard opens at once, text selected |
| Property popup chip | `PropertyPopupContent` | "⇱ In effect" (`nodeExposable`, `toggleNodeExposed`) |
