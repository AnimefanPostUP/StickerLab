# Sticker Lab

Made with Claude Code + Gemini

Android 16 (API 33+) companion app to **StickerCreator**: turns stickers into funny animated GIFs.
Same look and controls as StickerCreator (Material 3 dynamic colors, fill sliders with
illustrated tracks, icon tabs over a fixed-height panel, hover panels, undo / redo).

**New here? Read the [user guide](docs/guide/README.md)**: step-by-step pages with screenshots
and annotated overview sheets of every screen.

## Build

Requires JDK 17+ and the Android SDK (platform 36). On this machine:

```bash
export JAVA_HOME="$LOCALAPPDATA/Programs/Temurin-21"
./gradlew assembleDebug          # or install.bat with the phone connected
./gradlew testDebugUnitTest      # GIF encoder + rendering checks
```

The rendering test (Robolectric, native Skia) writes a contact sheet of every preset and some
GIFs to `app/build/render-check/`.

## Windows (desktop)

`desktop/` is Sticker Lab for Windows (Compose for Desktop). It compiles the **same sources** as
the Android app (`app/src/main/java` and `core/src/main/java`, unchanged), so projects, prefabs and project files are the
same on both. What Android has and the desktop has not lives in `desktop/src/main`:

- `android/…`, `androidx/…`: a compatibility layer: `android.graphics` on Skia (the engine Android
  draws with), Context / Uri / SharedPreferences / ContentResolver on the file system, activity
  result launchers as Windows file dialogs, `BackHandler` on Esc / the mouse back button.
- `com/subspace/stickerlab/…`: desktop versions of the Android-only files (listed in
  `desktop/build.gradle.kts`): GPU effects off (CPU rendering), MP4 export through `ffmpeg`
  (if installed), animated thumbnails, and `desktop/Main.kt` (the window).

```bash
./gradlew :desktop:run                      # data in %APPDATA%\StickerLab
./gradlew :desktop:run -PappHome=C:/tmp/sl  # try things in another data folder
./gradlew :desktop:test                     # the Android unit tests, against the desktop graphics
./gradlew :desktop:packageMsi               # installer (desktop/build/compose/binaries)
```

Exports go to Pictures\StickerLab (GIF) and Videos\StickerLab (MP4); "Share" shows the file in
Explorer. Drop pictures or project files on the window to import them.

## Getting stickers in

- **From StickerCreator**: the home screen lists Pictures/StickerCreator (asks for photo access).
- **Share**: in StickerCreator tap Share → "Animate in Sticker Lab".
- Gallery (photo picker) or Files (keeps PNG / WebP transparency).

Each import becomes a project (`filesDir/projects/<id>`: sticker.png, doc.json, meta.json, thumb.png).

## Editor

**Landscape**: turn the device (or fix it in Settings › Visual › Layout › Screen: Auto, Portrait, Landscape) and
the preview is on the left, the top bar over it and the timeline under it; on the right, as tall as the screen, are
the panels and menus, with the tabs in a column at the screen's right edge. Drag the thin line at the panel's left edge
for the width. The arrows in the preview's top corners hide / show its tools: transform tools on the left,
view buttons on the right.

A project is a **scene**: several elements in a hierarchy: images, particle systems,
**Empties** (invisible placeholders with position, rotation, scale and motion) and **Folders**
(organize only). An element inside another one lives in its coordinate system: it moves, turns,
scales and fades with it (follow switches per element; drawn in front of or behind its parent).
Folders are skipped for positions, but hide / fade their content.

**FX Bundles** are containers that carry effects and motion and apply them to their **parent**
(a folder / empty parent: everything in it; at the top level: the whole scene), their **content**
(moving as one or each on its own) or the **siblings below** them (like an adjustment layer);
optionally only images / particles, before or after the element's own effects. Hide one to
switch it off; duplicate it or save it as a prefab to reuse it.
Old projects are upgraded automatically (one image element, its color effects become effect modifiers).

| Tab | What |
|---|---|
| Layers | Navbar: **Hierarchy**, **Depth** (a colored line per element in a gutter on the left at its camera depth, left = near, right = far: drag it to set the depth; field of view, layer spacing and focus above; previews through the camera) and **Timeline** (every element folds out into its curves over the loop: speed curves of motions and animated effects, value curves; tap one to edit it, copy / paste it, link value curves through a global curve). Hierarchy (images highlighted): add stickers (gallery / files), particle systems (presets), folders and empties; reorder among siblings, attach / move into, put into a new folder or empty, hide, duplicate or delete with content, copy / paste effects and motion. Re-parenting keeps an element where it is on screen. |
| Element | Position, scale, rotation, size, opacity of the selected element, which parent transform it follows; particle settings (count, cycles, life, emitter, speed, gravity, drag, noise, sizes, fades, falloff, colors, spin, sprite = an image). |
| Element › Texture › **Texture Editor** | Its own full screen for a Texture element (a Shape can be turned into one): primitives with settings, paths, painted pixel layers and groups in a hierarchy of their own, with brushes, selections, masks, blend modes, effects on single parts or groups, and depth (parallax). Shapes can be combined, turned into paths and into pixels. The scene gets the finished picture; see `docs/texture-editor.md`. |
| Motion | Bounce, Squeeze, Wobble, Spin, Roll, Pulse, Shake, Hover, Flip, Punch, Dash, Orbit and many more; **Depth** motions move nearer and further through the camera's field of view (Depth float / bounce / shake, Fly in / out, Orbit in depth, Tunnel; for the whole scene on the camera: Layer wave, Unfold layers, Parallax sway). Each effect can turn around its own anchor (default, a named anchor or an own point, with move / scale / rotate follow switches). Particles: motion per particle or for the whole system. |
| Bones | Only for an element with Bones (Motion › Add motion › Bones): the bone system's settings (floppiness, stiffness / springiness shifts, smooth skin, angle limits), painted weights on / off, and its bones by name (each can show its name on the preview while selected). **Edit bones** opens the Bone Editor: the element alone (scene / children optional), still; locked = rest pose, unlocked = drag the handle (bottom right) to shake it with live physics. Tools at the left (Animate, then a color per group), their options and upright sliders at the right, each value with an on / off button: Bones (green + / red − joints), Wire (cut / connect), Brush (stiffness, springiness, stretch, squish, limit: + / −, or Set), Tune (picked bones, Spread to connected ones), Lasso (areas with Bezier outlines), Cuts, Grid, Weight (painted weights: Add, Set, Blur, Smear; weakening a bone strengthens its neighbors). Burger menu: split view (the element animated with a test motion on top, own zoom / pan), scene, children, speed and frame multipliers. Layers › Bones lists the bones; drop an element onto one to hang it on that bone. |
| Effects | Modifier stack: add any effect several times, reorder, blend mode (replace, over, behind, multiply, screen, overlay, add, soft light, difference, color, hue, luminosity), opacity, clip to the element, anchor; for particles: per particle / relative to the system / global. Effects include adjust, hue cycle, strobe, invert, tint, rainbow, pattern, posterize, gradient map, glow, outline, shadow, shine, scanlines, vignette, pixelate, wave, RGB split, glitch, zoom blur, **motion blur**, **afterimage chain** (colored fading copies, frozen snapshots or smooth, glow), **speed lines**, **rain**, sparkles, trail, caption, hearts and memes (deep fry, vaporwave, "triggered", JPEG). The **Depth** page has 41 effects that go by how far away each layer is (depth of field, focus pull, fog, layer shadows, light shafts, depth scan, outline, 3D wiggle, dolly zoom, reveal …): made for the camera; on an element they work as if it were round. |
| Key | Color key per image element. |
| Anchors | Named points on an element or in the frame (follow its move / scale / rotation, default on); place them by tapping the preview; use as pivot of all motion of chosen elements or pick them in any effect. |
| Backdrop | Scene background (solid / patterns). |
| Output | Size, frames, frame rate (the lock button next to it unlocks up to 120 fps and 1200 frames: the higher rates are WebP and video only, GIF keeps its nearest rate), transparency, colors, dither. |
| Library › Prefabs | Library split into **FX Bundles**, **Scenes**, **Groups & Empties** and **Particles**, with animated thumbnails of your sticker. FX Bundles go into the selected element; scenes replace the scene (your images fill its placeholders); groups and particles are added at the selection. Save the selected element with its content, or the whole scene; images become placeholders. Old saved looks are taken over as FX Bundles / scenes. |

**Copy / paste / link:** tap a value's label (underlined) for its property panel: copy, paste, add as new,
or link it to another value (factor, offset, curve, remap to range). Links, effects and every
kind of value (number, color, text, anchor, motion, particles) have their own clipboard slots.

Every effect and particle system repeats a whole number of times per loop, so the GIFs loop
seamlessly (checked by tests).

## How it works

- **[docs/render-pipeline.md](docs/render-pipeline.md)**: how a frame is drawn, cached and exported.
  Details, exceptions and measured gains: [docs/render/](docs/render/). As clickable graphs: `docs/render-pipeline.html`.
- `anim/FrameRenderer.kt`: draws every frame, on the GPU (render nodes and AGSL shaders) or on the CPU (the reference and
  the fallback); preview = export.
- `anim/StickerPrep.kt`: downscaling in halving steps, color key and the key mask.
- `gif/`: own GIF89a encoder: per-frame palette (exact if ≤ 256 colors, else median cut on a
  15-bit histogram), optional Floyd–Steinberg, LZW; on/off transparency with matte-blended edges.
- Preview: the frame on screen first, then the rest of the loop ahead of playback on several threads, kept until the
  document changes.

What the app can do: [feature list](docs/guide/08-feature-list.md).
