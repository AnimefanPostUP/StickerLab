# 8 · Feature list

[← Export](07-export.md) · [Guide](README.md) · Next: [Effects, motions and particles →](09-effect-list.md)

Everything the app can do, by area. State: version 0.16.0 (preview).

## In numbers

| | |
|---|---|
| Effects | about 2,400: some 1,600 tiles in the menu, the others as variants of those |
| Background styles | 638 |
| Motions | 228 |
| Ready-made particle systems | 91 |
| Particle shapes / trail textures / animated spritesheets | 1,144 / 637 / 77 |
| Nodes | 114 |
| Element kinds | 12 |

## Projects

- Import from the gallery, files, StickerCreator or another app's *Share*; a GIF becomes a spritesheet
- Folders with icon and color, sorting, search above the keyboard, selecting several
- Project files to share or move (`.stickerlab.zip`), export of many projects at once
- Saves itself; a file is written whole or not at all
- **Earlier saves:** 6 per project by default (3 to 50), and as many of your own; go back to one or open it as a copy
- **Trash:** deleted projects and elements can be put back for 30 days
- Undo and redo for every change, also after closing the project
- A project that cannot be read is not written over: a copy is opened instead
- Backup of presets and settings, with projects if wanted

## Scene

- Images, text (18 fonts), shapes, textures, particle systems, Panels (backgrounds), folders, Empties
- **FX Bundle:** effects and motion for its parent, its content or everything below
- **Fake motion**, **Fake time**, **Force field** (for particles, bones or both), **Collider** (particles bounce off it, bones bend around it)
- Nesting with position, rotation, scale and opacity taken over; linked copies
- 12 blend modes between elements
- Several elements selected at once: moved, turned and scaled as one or each for itself, shared effects edited together
- Texture Editor: vector parts, painted pixel layers, masks and effects in a screen of its own

## Camera and depth

- Camera with motion and effects of its own, zoom, stretch, framing and roll
- None, Depth (size and movement, field of view in degrees) or Parallax (movement only), which can be inverted
- Zero depth as a fixed value or taken from an element
- Plane view: the layers from the side, to drag them nearer or further
- 41 depth effects, 9 depth motions, Depth nodes

## Placing and motion

- Box with handles on the preview (move, turn, scale, stretch) and tools for free, move, rotate and scale
- Several motions per element, added up or overwriting, each with its own speed curve, pivot and target
- Drawn paths, recorded movement, motions that follow or react to another element

## Bones

- Joints and bones with floppiness, stiffness, springiness, stretch and angle limit
- **Weightless bones** that only join others
- **Lassos** drawn freehand or point by point, for areas, picking bones, Brush and Weight
- **Areas:** parts with settings of their own and a soft blend to their neighbors; outlines are Bezier curves with handles
- **Firm edge** of areas: their outline is not dented by what bends it
- **Grid physics:** the picture as a net held by the bones that bounces and squishes, and pulls on the bones; for all bones and for each one; worked out on the graphics chip
- Bones stop at transparent gaps (*Cut at gaps*)
- **Cuts:** lines drawn into the picture that act like a gap; the sides come apart
- Painted weights: add, set, blur, smear; brush falloff curve; stops at transparency; brush or lasso
- Bone list with wires between connected bones, letters for branches, renaming several at once
- Several bones or areas picked at once, with a lasso, along the strand or inverted, a chain of bones by holding and dragging; changes can spread to connected bones
- Keyframes with recording and blending; force fields; elements can hang on a bone

## Effects

- Any number per element: order, blend mode, opacity, on / off
- Tabs: Effects, Decals, Backgrounds, Screen space, Borders, Text
- Variants of an effect, and your own saved ones
- Copies in formations, trails and crowds, with or without the original
- Effects, motions and nodes: copy, paste, link, variants in a small window that can be moved
- Animated preview of every effect in its header, 1 to 36 frames of the loop
- **Where:** everywhere, edge, middle, one side, bright or dark parts, one color, around a point
- **When:** always, once, bursts, double beat, random moments, 8 steps
- **Gradient** in place of an effect's colors
- **Shapes of patterns**: a particle shape, a trail or another element as the shape of about 125 Backgrounds, of Pattern, Halftone, LED panel, Dot matrix and most
  effects with a shape to choose; the shape's size and the grid's width and height set separately
- 25 outlines that run along the real edge of the element, also around holes: shapes, any particle line, text, rope, vine, fur, chain, zipper, comets…
- Patterned borders follow the frame or the outline of the element
- Choices of sides, directions, orders, motions, fills, colors and patterns are picked by icons
- **Shape pattern** and **Line pattern**: backgrounds from settings (shapes, 7 grids, 10 motions, scaling, rotation, colors, timing; 12 ways to join with lines), with 68 ready-made variants
- **Variation** of every camera move, light and warp: plays backward, back and forth, in steps, with a rest or in surges; wanders about; turned, mirrored, in cells; blurred by its movement; red and blue lag apart; lights flicker, blink, fail or change color; spotlights with striped, soft or hard beams and pools in any particle shape
- About 140 ready-made variants of warps, camera moves, lights and spotlights with these
- **Gem sparkles** background with an amount and a shape (glint, star, rays, diamond, cut gem, round or any particle shape)
- **Living backgrounds:** water, mist and stripes behind the scene that the elements' movement stirs
- **Water glass / Water over what's behind:** bends what is behind an element (or a chosen element) like real water
- **Light up changes:** pixels that change start to glow and fade again
- **Water, smoke & waves:** simulations that loop without a seam: water that bends the picture, waves, smoke, self-made
  black and white patterns
- **Mask:** by a layer, children, everything below, a grab write, a buffer, a shape, a trail or another effect; cuts the
  layer, one effect or all after it
- Direction settings as arrows, with a free direction
- Search over names, variants and descriptions, words in any order; favorites

## Nodes

- 114 nodes: textures, color, math, vectors, filters, element, bone and particle data ([list](10-node-list.md))
- Effects node, Motions node and Repeat inside a graph
- Buffers and Trail for pictures kept between frames; grab writes across the scene
- Depth in and out, also per pixel
- GLSL, HLSL and Shadertoy shaders, single code functions
- Groups, jumps, junctions, fields as inputs of the effect, node previews, value ranges, a split preview
- Saved as prefabs

## Particles

- Up to 16 different particles per system, each with its share in % and made of several blended shapes
- Emitters by picture, set with handles on the preview; direction and spread on circles
- A shape or the picture of another element as the emitter: all of it or its outer skin, only sides facing one way, bright or
  dark parts, in the colors of its pixels; particles fly straight off the skin
- Distance, or speed and lifetime; gravity, drag, noise (with an overlay), spin, force fields
- Random values per particle with a distribution curve
- Color over life; trails with texture, color, opacity and blending of their own

## Reuse

- Copy, paste and link numbers, colors, texts, anchors, motions, effects, particles and curves
- Pins and globals (in steps, with ranges set by dragging, searched, filtered, one row each), value curves, random values over the loop
- Prefabs: FX Bundles, scenes, groups, particles, backgrounds, node effects; a menu for each kind to try them in, with search, favorites, names, descriptions and tags

## Export

- GIF, animated WebP, MP4 and a single PNG frame; saving to the gallery or sharing
- Soft transparency for GIFs: glows and fades as a fine grid, round dots or grain
- Up to 128 frames, unlocked up to 1200 frames and 120 fps (WebP and video)
- Frame count fitted to spritesheets, shown as *30 (+2)*; the length stays
- Transparency with edge color and alpha clip, 16 to 256 colors, dither, WebP quality
- Video with several loops
- Saving a variant of the project under a suffix while working on
- Many projects at once as GIF, WebP or MP4, with doubled frame rate if wanted (all, or only those below a set rate)

## Editor

- Portrait and landscape, panels of adjustable size
- Preview through the camera, focus on the selected element, helper drawings, preview backgrounds, zoom and lock kept per project
- Timeline with step and jump buttons (frames or markers)
- Playback of every 2nd or 4th frame while editing, performance mode, power save, RAM saver, performance overlay
- Frame debugger: the frame up to an element, the path with wires to what is rerendered, the drawing order, every step as a picture, all links
