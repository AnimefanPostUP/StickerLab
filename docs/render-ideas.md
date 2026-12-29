# Rendering: ideas for later

Not built yet. The gains are estimates; measure with Settings → Debug → *Find delays* and *Speedups* on a phone.

| Idea | What it does | Expected gain |
|---|---|---|
| **Reuse buffers and the drawing setup** | Every frame shown and every layer kept gets a new graphics buffer and a new renderer, thrown away afterwards. Reusing the renderer was about 8 % faster once, but some frames showed old content; reusing only the buffers avoids that. An empty 64 px frame takes about 3 ms, so there is not more than that to win per frame or stop. | Small to medium, mostly in small, simple frames |
| **One set of blurs per element** | Glow, Bloom and Shadow each blur the same picture. They could share it when the picture and the radius match. | Small to medium, only in such stacks |
| **Relight and other bevels in fewer pictures** | One Relight takes about 20 frame-sized pictures, nearly all of them to find the distance to the outline (a pack twice as wide, one step after the other). It could search only the box the picture lies in, or keep the distances while the outline does not change. | Large where Relight or a material with a bevel is used |
| **Skip what is fully covered** | Everything below a solid, full-frame layer is still drawn. It could be left out without changing the picture. | Large where it applies, otherwise nothing |

Also open:

- **Kept layers can cost more than they save**: in a project without bones they now take as long as drawing everything (35 ms and 34 ms, 2 stops a frame of about 6 ms each).
- **Passes with several steps** (`GpuChains`) still get cut and blended in passes of their own; the others do it in their shader (`GpuEnding`).

Looked at and left out: effects that cut and blend in their own shader (41 → 47 ms at 1024 px) and frames prepared before their turn (12.2 → 12.5 ms), Bones moved by a shader inside the frame (`MeshMap`: 15.6 ms instead of 13.1), several frames on the chip at once (slower on an Adreno 750, see `GpuFx.gpuSlots`), a renderer of its own in Vulkan (nearly a thousand effects to port).
