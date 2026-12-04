# Sticker Lab

Android 16 (API 33+) companion app to **StickerCreator**: turns stickers into funny animated GIFs.
Same look and controls as StickerCreator (Material 3 dynamic colors, fill sliders with
illustrated tracks, icon tabs over a fixed-height panel, hover panels, undo / redo).

## Build

Requires JDK 17+ and the Android SDK (platform 36). On this machine:

```bash
export JAVA_HOME="$LOCALAPPDATA/Programs/Temurin-21"
./gradlew assembleDebug          # or install.bat with the phone connected
./gradlew testDebugUnitTest      # GIF encoder + rendering checks
```

The rendering test (Robolectric, native Skia) writes a contact sheet of every preset and some
GIFs to `app/build/render-check/`.

## Getting stickers in

- **From StickerCreator**: the home screen lists Pictures/StickerCreator (asks for photo access).
- **Share**: in StickerCreator tap Share → "Animate in Sticker Lab".
- Gallery (photo picker) or Files (keeps PNG / WebP transparency).

Each import becomes a project (`filesDir/projects/<id>`: sticker.png, doc.json, meta.json, thumb.png).

## Editor

| Tab | What |
|---|---|
| Motion | Bounce (squash on landing), Squeeze (jelly), Wobble, Spin (ease), Roll (across the frame, wraps), Pulse (heartbeat), Shake (twist), Hover (drift), Flip. Combine freely. |
| Color | Hue cycle, Rainbow bands (color blend, keeps black lines), Strobe, Tint pulse, Invert flash; brightness / contrast / saturation. |
| Key | Color key with tolerance / softness; "only connected to the outside" (flood fill) removes the white die-cut border but keeps white eyes; edge un-mixing (no halo); invert. |
| Backdrop | Solid, Rainbow, Stripes, Rays, Checker, Dots, Flash – **behind** the sticker, **inside** it (masked, with blend modes) or in the **keyed area** (e.g. a rainbow border). |
| Output | Size, sticker size, frames, frame rate, transparent / background, edge (matte) color, colors, dither. |
| Presets | Animated previews with your sticker; save your own looks. |

Every effect repeats a whole number of times per loop, so the GIFs loop seamlessly (checked by a test).
Tapping the open tab switches its whole group off / on, as in StickerCreator.

## How it works

- `anim/FrameRenderer.kt`: one software Canvas per frame (preview = export). Motion = a matrix
  per frame; color effects = a ColorMatrix plus gradient blends (BlendMode.COLOR etc.) masked
  back to the sticker with a DECAL bitmap shader.
- `anim/StickerPrep.kt`: downscaling in halving steps, color key and the key mask.
- `gif/`: own GIF89a encoder: per-frame palette (exact if ≤ 256 colors, else median cut on a
  15-bit histogram), optional Floyd–Steinberg, LZW; on/off transparency with matte-blended edges.
- Preview: frames rendered on demand on one background thread, cached until the document changes.

## Status / next steps

- Not yet tested on a device (rendering and GIF output are verified on the JVM).
- Ideas: animated WebP / MP4 export, WhatsApp animated sticker packs, text captions, multiple
  stickers per scene, a "keyframe" timeline.
