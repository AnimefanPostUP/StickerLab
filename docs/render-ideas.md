# Rendering: ideas for later

Not built yet. The gains are estimates; measure with Settings → Debug → *Find delays* and *Speedups* on a phone.

| Idea | What it does | Expected gain |
|---|---|---|
| **Reuse buffers and the drawing setup** | Every frame shown and every layer kept gets a new graphics buffer and a new renderer, thrown away afterwards. Reusing the renderer was about 8 % faster once, but some frames showed old content; reusing only the buffers avoids that. An empty 64 px frame takes about 3 ms, so there is not more than that to win per frame or stop. | Small to medium, mostly in small, simple frames |
| **One set of blurs per element** | Glow, Bloom and Shadow each blur the same picture. They could share it when the picture and the radius match. | Small to medium, only in such stacks |
| **Relight and other bevels in fewer pictures** | One Relight takes about 20 frame-sized pictures, nearly all of them to find the distance to the outline (a pack twice as wide, one step after the other). It could search only the box the picture lies in, or keep the distances while the outline does not change. | Large where Relight or a material with a bevel is used |
| **Skip what is fully covered** | Everything below a solid, full-frame layer is still drawn. It could be left out without changing the picture. | Large where it applies, otherwise nothing |

## Other kinds: not the drawing itself

None of these changes a picture. In the order worth trying; only the first is known to happen, the others need measuring.

| Idea | What it does | Expected gain | Effort |
|---|---|---|---|
| **Rest in the background** | Leaving the app only saves the project: playback and the frames drawn ahead go on. Android once closed the app for using too much of the processor there. Stop both on leaving, go on when back. | Battery, heat; fewer times closed by Android | Small |
| **Tell Android what is urgent** | A performance hint session (Android 12+) names the drawing threads and the time a frame may take, so the clock goes up in time instead of after the fact. | Unknown; most in short frames after a pause | Small |
| **Code ready after installing** | A baseline profile has Android compile the app's most used code when it is installed; now it learns that over the first uses. | First start and the first minutes after an update | Small to medium |
| **Prepare shaders ahead** | The first frame of an effect waits for its shaders to be compiled. A project's could be compiled in the background when it is opened, an add menu's while it is open. | Fewer hitches when an effect is first seen | Medium |
| **The faster way, measured on each phone** | Effects with two ways (`GpuFast.older`) are sorted by one phone's numbers. The app could time both once and remember, as Grid physics does. Only for effects that look the same either way. | Small on the phone measured, more on others | Medium |
| **Finished frames kept on disk** | Reopening a project draws its whole loop again. The last loop could be kept, compressed, and shown at once. | Large when reopening; none while editing | Medium |
| **Fewer workers when warm** | A warm phone slows down for everything. Drawing ahead with fewer threads before that keeps it even. | Long sessions | Small |
| **Optimized release build** (R8) | Shorter, faster code and a smaller app. Needs care: what is looked up by name (saved projects) must be kept. | Small for drawing, some for lists and menus | Medium, needs the full tests |
| **Grid physics in native code** | The net is worked out in Kotlin. In Rust, several points at a time, it should be faster; the result must stay the same. | Only edits of the net (now 0.13 to 0.18 s) | Medium |

## Also open

- **Kept layers can cost more than they save**: in a project without bones they now take as long as drawing everything (35 ms and 34 ms, 2 stops a frame of about 6 ms each).
- **Passes with several steps** (`GpuChains`) still get cut and blended in passes of their own; the others do it in their shader (`GpuEnding`).

Looked at and left out: effects that cut and blend in their own shader (41 → 47 ms at 1024 px) and frames prepared before their turn (12.2 → 12.5 ms), Bones moved by a shader inside the frame (`MeshMap`: 15.6 ms instead of 13.1), several frames on the chip at once (slower on an Adreno 750, see `GpuFx.gpuSlots`), a renderer of its own in Vulkan (nearly a thousand effects to port).
