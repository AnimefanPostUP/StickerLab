# Effect ideas 07 — Text (ModGroup.TEXT)

70 new effects that act on the letters of a Text element. Format: **Title** · `ENUM_NAME` (must start with `TEXT_`) · kernel kind — what it does.

## Motion per letter
1. **Wave Ride** · `TEXT_WAVE_RIDE` · warp — Letters bob as if riding a long swell, each tilted along the wave slope.
2. **Heartbeat Letters** · `TEXT_HEARTBEAT` · warp — Every letter does a double pulse in a rolling order.
3. **Pendulum Hang** · `TEXT_PENDULUM` · warp — Each letter swings from its top like a hanging sign.
4. **Rubber Letters** · `TEXT_RUBBER` · warp — Letters stretch and squash with lagging elasticity.
5. **Hopscotch** · `TEXT_HOPSCOTCH` · warp — Letters hop up one after another in a skipping pattern.
6. **Typewriter Bounce** · `TEXT_TYPE_BOUNCE` · warp — Each letter lands on the line with a small bounce as it appears.
7. **Elevator Letters** · `TEXT_ELEVATOR` · warp — Letters rise and sink between floors at different times.
8. **Seesaw** · `TEXT_SEESAW` · warp — Neighboring letters alternate up and down like a seesaw.
9. **Ripple Through** · `TEXT_RIPPLE_THROUGH` · warp — A ring of displacement moves through the word.
10. **Spring Coil** · `TEXT_COIL` · warp — Letters bounce on a spring that decays in amplitude.
11. **Tumbleweed** · `TEXT_TUMBLE` · warp — Letters roll along the baseline and settle.
12. **Fish Swim** · `TEXT_SWIM` · warp — Letters wriggle with a swimming body wave.
13. **Zipper Letters** · `TEXT_ZIPPER` · warp — Odd letters slide up while even letters slide down.
14. **Shuffle Cards** · `TEXT_CARD_SHUFFLE` · warp — Letters swap places like shuffled cards, then return.
15. **Leapfrog** · `TEXT_LEAPFROG` · warp — Letters hop over their neighbors in an arc.
16. **Ferris Wheel** · `TEXT_FERRIS` · warp — Letters ride around a wheel and return to the line.
17. **Pop Rocks** · `TEXT_POP_ROCKS` · warp — Letters twitch and jump randomly like popping candy.
18. **Slinky Stairs** · `TEXT_SLINKY` · warp — Letters step down in a rolling slinky motion.
19. **Chain Reaction** · `TEXT_CHAIN_REACTION` · warp — One letter kicks off a chain of knocks along the word.
20. **Gravity Drop & Stack** · `TEXT_GRAVITY_STACK` · warp — Letters fall from above and pile up at the baseline.

## Appearing and disappearing
21. **Ink Spread In** · `TEXT_INK_SPREAD_IN` · mask — Letters bloom out of a drop of ink.
22. **Flash Print** · `TEXT_FLASH_PRINT` · mask — Letters flash white and reveal as a crisp print.
23. **Burn In** · `TEXT_BURN_IN` · mask — Letters char into view with glowing edges.
24. **Ice Over** · `TEXT_ICE_OVER` · mask — Frost creeps across the letters to freeze them.
25. **Sand Write** · `TEXT_SAND_WRITE` · mask — Letters are drawn as by a finger in sand.
26. **Smoke Away** · `TEXT_SMOKE_AWAY` · mask — Letters turn to smoke and drift upward.
27. **Paint Roller** · `TEXT_ROLLER_IN` · mask — A roller sweeps over and fills the letters.
28. **Domino In** · `TEXT_DOMINO_IN` · warp — Letters tip over upright one after another.
29. **Pixel Assemble** · `TEXT_PIXEL_ASSEMBLE` · warp — Each letter builds from flying pixel blocks.
30. **Shatter Out** · `TEXT_SHATTER_OUT` · warp — Letters crack and fall as shards.
31. **Wind Blow Out** · `TEXT_WIND_OUT` · warp — Letters are blown away in a stream of fragments.
32. **Vacuum Suck** · `TEXT_VACUUM` · warp — Letters are pulled into a point and vanish.
33. **Blink Pop** · `TEXT_BLINK_POP` · warp — Letters blink on and off in a random sequence.
34. **Laser Scribe** · `TEXT_LASER_SCRIBE` · mask — A bright dot traces and burns each letter.
35. **Curtain Rise** · `TEXT_CURTAIN_RISE` · mask — A curtain over the letters rises to expose them.
36. **Peel Off** · `TEXT_PEEL_OFF` · warp — Letters peel away like stickers.
37. **Trapdoor Drop** · `TEXT_TRAPDOOR` · warp — Letters fall through the floor hatch by hatch.
38. **Crowd Chant Build** · `TEXT_CHANT_BUILD` · warp — Letters grow in size one at a time with a thump.

## Color and light on letters
39. **Gold Foil Sweep** · `TEXT_GOLD_SWEEP` · recolor — A bright foil band glides over metallic letters.
40. **Chrome Roll** · `TEXT_CHROME_ROLL` · recolor — Reflections scroll vertically across chrome letters.
41. **Glass Letters** · `TEXT_GLASS` · recolor — Translucent letters with bright edge highlights.
42. **Gradient Cycle** · `TEXT_GRADIENT_CYCLE` · recolor — A multi-color gradient slides through the letters.
43. **Per-Letter Hue** · `TEXT_HUE_LETTERS` · recolor — Each letter has its own hue that rotates over time.
44. **Neon Sign Break** · `TEXT_NEON_BREAK` · recolor — Some letters flicker and die like a broken sign.
45. **Candy Cane Stripes** · `TEXT_CANDY_STRIPES` · recolor — Diagonal red-and-white stripes scroll across letters.
46. **Lava Letters** · `TEXT_LAVA` · recolor — Molten orange cracks pulse inside dark letters.
47. **Galaxy Fill** · `TEXT_GALAXY_FILL` · recolor — Stars and nebula fill the letters.
48. **Water Fill** · `TEXT_WATER_FILL` · mask — A liquid line rises inside the letters, sloshing.
49. **Lightning Letters** · `TEXT_LIGHTNING` · draw — Electric arcs jump across and between letters.
50. **Pastel Pulse** · `TEXT_PASTEL_PULSE` · recolor — Soft colors fade in and out per letter.
51. **Holographic Text** · `TEXT_HOLO` · recolor — Rainbow sheen that shifts like a hologram sticker.
52. **Rust Over** · `TEXT_RUST` · recolor — Rust spots spread slowly across the letters.
53. **Shadow Chase** · `TEXT_SHADOW_CHASE` · draw — A shadow runs around each letter's outline.
54. **Underlit Letters** · `TEXT_UNDERLIT` · draw — A glow below the letters like a footlight.
55. **Outline Draw** · `TEXT_OUTLINE_DRAW` · draw — Only an outline draws itself around each letter, then fills.
56. **Ticker Light Bulbs** · `TEXT_BULBS` · draw — Letters made of marquee bulbs that chase.

## Structure and layout
57. **Stretch Justify** · `TEXT_STRETCH_JUSTIFY` · warp — Spacing breathes between letters, keeping a fixed width.
58. **Case Flip** · `TEXT_CASE_FLIP` · warp — Letters flip between upper and lower case in a wave.
59. **Font Cycle** · `TEXT_FONT_CYCLE` · warp — Letters step through different weights in a ripple.
60. **Mirror Word** · `TEXT_MIRROR_WORD` · warp — The word reflects below with a wavering mirror.
61. **Letter Orbit Pairs** · `TEXT_PAIR_ORBIT` · warp — Neighboring letters orbit each other.
62. **Word Stack Drop** · `TEXT_WORD_STACK` · warp — Words drop onto each other in a stack.
63. **Karaoke Bounce Ball** · `TEXT_BOUNCE_BALL` · draw — A ball bounces from letter to letter.
64. **Subtitle Burn** · `TEXT_SUBTITLE_BURN` · draw — Words highlight in turn like captions.
65. **Redacted Reveal** · `TEXT_REDACTED` · mask — Black bars wipe away to show the letters.
66. **Ransom Reshuffle** · `TEXT_RANSOM_SHUFFLE` · warp — Letters change cut-out styles on each beat.
67. **Scroll Wheel Letters** · `TEXT_ODOMETER` · warp — Letters roll vertically like an odometer.
68. **Cursor Blink Erase** · `TEXT_CURSOR_ERASE` · mask — A cursor deletes the word letter by letter.
69. **Stencil Spray** · `TEXT_STENCIL` · mask — Letters are sprayed through a stencil with overspray.
70. **Depth Tunnel Text** · `TEXT_DEPTH_TUNNEL` · warp — Copies of the word recede into a tunnel behind it.
