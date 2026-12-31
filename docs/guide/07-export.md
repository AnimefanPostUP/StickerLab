# 7 · Export

[← Reuse](06-reuse.md) · [Guide](README.md) · Next: [Feature list →](08-feature-list.md)

## Step 1: check the Output tab

<img src="screens/output.jpg" width="300">

The header sums it up, for example *512 × 512 px export · 400 px editor · 73 frames · 3,65 s ·
20,0 fps*.

- **Resolution**: the size of the exported file, and the (smaller, faster) size of the editor
  preview.
- **Timing**: number of **frames**, **frame rate** and the resulting **length**. The lock next
  to the frame rate unlocks up to **120 fps** and **1200 frames**. Rates above what GIF can
  do are for WebP and video; a GIF uses the nearest rate it supports.
  **Fit frames to spritesheets** and **Frames in steps of** round the count to a better fitting one without changing the length.
- **Background**: transparent or a color. For transparent GIFs, *Edge color* is the color the
  soft edges are blended with (pick your chat background). *Alpha clip* sets where see-through
  starts.
- **Colors & file size**: the number of colors and **dither** (smoother gradients, larger file).
- **Use for new projects** makes these settings the default.

Video has no transparency. A GIF without it cuts at 50 %.

**Soft transparency (GIF)**, under *Background*: a GIF pixel is either solid or empty. With this on, glows,
shadows and fades become a pattern of solid and empty pixels that looks see-through: *Fine grid*, *Round dots*
or *Grain*, with a dot size of 1 to 4 px. Hard edges stay clean, the file gets larger, and it takes the place
of the alpha clip for GIFs.

## Step 2: save or share

<img src="screens/editor-export.jpg" width="320">

1. Tap the **save icon** in the top bar.
2. Pick **GIF**, **WebP** or **Video (MP4)**. The dialog repeats size, frames, length and
   background.
3. **Save** puts the file in your gallery (Pictures/StickerLab for GIF and WebP, Movies/StickerLab for video);
   **Share** sends it straight to another app.

**Save frame** in the same window saves the frame on screen as a PNG. For video you choose how many **loops** it plays.

**Save project as duplicate** in the same window (and in the Output tab) keeps a variant of the project: it asks for a suffix and saves
everything as it is now as a project of its own. You keep working in the one that is open; it does not change.

**Video on Android 14 and newer** is drawn straight into the encoder, without using the app's Java memory for the frames. If
that does not work on a phone, the app switches to the older way by itself.

**Many at once.** *Export animations…* on the home screen saves several projects as **GIF**, **WebP** or **MP4**, each with its own
output settings. **Resolution** gives all of them the same size (*As set* keeps each project's). **Double the frame rate** draws twice the frames in the same length (up to 50 fps for GIF, 120 fps for the others);
**Only below a frame rate** does that just for animations slower than the number you set. The projects stay as they are. For MP4,
**Loops** sets how often every video plays its loop; *Auto* repeats short ones until the video is at least 3 seconds long. Effects that read earlier frames count in frames, so their trails get shorter
when the rate is doubled (see [Getting started](01-getting-started.md#step-3-back-up-and-move-projects)).

Next: [Feature list →](08-feature-list.md)
