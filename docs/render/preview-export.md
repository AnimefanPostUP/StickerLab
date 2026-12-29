# Preview and export

Part of the [render pipeline](../render-pipeline.md). Who draws which frame when.

## The threads

| Who | Draws |
|---|---|
| Render thread | the frame on screen if it is not finished yet |
| Workers (`renderAhead`) | the rest of the loop. Number: cores − 2, between 1 and 5, and as many as the free Java heap holds; *Workers* in the settings overrides it |
| Main thread | nothing. It shows finished frames |

Workers run at a lower priority. With more workers than cores they had taken them from the frame on screen.

## After an edit

1. The document changes. If the current frame is not at hand, the render thread draws it. The old frame stays on screen until then,
   and playback keeps its pace.
2. The workers stop at the next frame boundary. The new ones wait until the old ones are really done, since each renderer belongs to one thread.
3. **0.12 s** without another change: frames the edit did not touch are taken over, then the workers start right after the playhead.
4. They wait while a frame for the screen is being recorded, and go on once it is with the GPU.
5. Something held in an add menu gets only the next **10 frames** until it is kept: most are let go of again.

Frame order: *stepped rendering* draws every second frame first and shows it in place of the missing one; *play every n-th frame* only
draws those. For long loops the workers keep a window ahead of the playhead filled, nearest first.

## Less work on purpose

| Setting | What it does (preview only) |
|---|---|
| Performance mode | leaves out blurs and other heavy effects, except the one that is open |
| Draft preview | motion blur with fewer copies, per-pixel values in Effects nodes with fewer steps |
| Power save | paused: only the frame on screen, with its Buffers |
| Preview size | 128 to 2048 px per project |

These are the only ones that change what you see. Exports ignore all of them.

## Off the screen

While the app is in the background or the screen is off (`EditorViewModel.away`), playback and workers rest and the kept layers are
freed. Exports go on. Workers wait between two frames, so nothing is lost.

## Shaders made ready

`ShaderWarm` draws effects once at 200 px, unseen, so that the driver has compiled them:

| When | What |
|---|---|
| 0.3 s after an effect is held in the add menu | that effect |
| 0.7 s after the add menu came to rest | the tiles in view, at most 40 |
| 4 s after opening a project | its effects that are off or hidden |

There are 60 ms between two, and it stops for exports and in the background. *Power save* leaves only the first. A first frame came
down from 19.4 to 5.7 ms on average, the longest from 55 to 20 ms.

The app's own code is prepared by `app/src/main/baseline-prof.txt`. For an APK installed by hand Android does that after the first start, mostly
while charging. So the first minutes after an update are not a fair measurement.

## Export

Every format draws at the output size with exact distortions. `ParallelFrames` runs the workers:

- Cores − 1, at most 6: the preview waits meanwhile.
- **Memory decides, not a guess**: a frame starts only while the Java heap is under 70 % full. Light frames run all at once, heavy ones thin
  out by themselves. A frame that runs out of memory is drawn again alone, after the scratch arrays are freed.
- At most *workers + 1* frames wait to be written. Each is let go of once it is.
- Frames that repeat are drawn once and written again.

| Format | On the worker | In order |
|---|---|---|
| GIF | reduce to the palette, dither, compress (native code, straight from the bitmap: no large arrays on the Java heap) | write; delays that do not divide evenly are spread over the frames |
| WebP | compress with soft transparency | write |
| MP4 | see below | encode |
| PNG | one frame | |

### Video

The edge is rounded down to a multiple of 16 and to what the phone's encoder takes. The loop is encoded **once**; further loops copy the
encoded data, so ten loops take hardly longer than one.

On Android 14+ (`GpuVideo`):

1. Workers give finished frames as hardware bitmaps: graphics memory, not Java heap.
2. Each is drawn into a buffer of the encoder, on the edge color, as video has no transparency.
3. A thread of its own takes the encoded data out. Otherwise the encoder could wait for that while a frame waits for the encoder.
4. The first video of each size is opened again and its first frame compared. If it looks wrong or anything fails, videos are converted by
   the CPU for the rest of the session, starting with this one.

It is there for memory, not for speed: 24 frames took 294 instead of 261 ms, but needed 1.5 MB of Java heap instead of 10 to 37 MB.
