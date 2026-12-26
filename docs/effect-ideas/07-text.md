# Effect ideas 07 — Text (ModGroup.TEXT)

70 new effects that act on the letters of a Text element. Format: **Title** · `ENUM_NAME` (must start with `TEXT_`) · kernel kind — what it does.

## Motion per letter
1. ✅ **Wave Ride** · `TEXT_WAVE_RIDE` · warp — Letters bob as if riding a long swell, each tilted along the wave slope. → TEXT_WAVE › Wave ride
2. ✅ **Heartbeat Letters** · `TEXT_HEARTBEAT` · warp — Every letter does a double pulse in a rolling order. → TEXT_MOVES
3. ✅ **Pendulum Hang** · `TEXT_PENDULUM` · warp — Each letter swings from its top like a hanging sign. → TEXT_HANG › Pendulum
4. ✅ **Rubber Letters** · `TEXT_RUBBER` · warp — Letters stretch and squash with lagging elasticity. → TEXT_JELLY › Rubber
5. ✅ **Hopscotch** · `TEXT_HOPSCOTCH` · warp — Letters hop up one after another in a skipping pattern. → TEXT_JUMP › Hopscotch
6. ✅ **Typewriter Bounce** · `TEXT_TYPE_BOUNCE` · warp — Each letter lands on the line with a small bounce as it appears. → was there: TEXT_DROP
7. ✅ **Elevator Letters** · `TEXT_ELEVATOR` · warp — Letters rise and sink between floors at different times. → TEXT_MOVES › Elevator
8. ✅ **Seesaw** · `TEXT_SEESAW` · warp — Neighboring letters alternate up and down like a seesaw. → TEXT_MOVES › Seesaw
9. ✅ **Ripple Through** · `TEXT_RIPPLE_THROUGH` · warp — A ring of displacement moves through the word. → TEXT_MOVES › Ripple through
10. ✅ **Spring Coil** · `TEXT_COIL` · warp — Letters bounce on a spring that decays in amplitude. → TEXT_MOVES › Spring coil
11. ✅ **Tumbleweed** · `TEXT_TUMBLE` · warp — Letters roll along the baseline and settle. → TEXT_ROLL_IN › Tumbleweed
12. ✅ **Fish Swim** · `TEXT_SWIM` · warp — Letters wriggle with a swimming body wave. → TEXT_MOVES › Fish swim
13. ✅ **Zipper Letters** · `TEXT_ZIPPER` · warp — Odd letters slide up while even letters slide down. → TEXT_MOVES › Zipper
14. ✅ **Shuffle Cards** · `TEXT_CARD_SHUFFLE` · warp — Letters swap places like shuffled cards, then return. → TEXT_SHUFFLE › Card shuffle
15. ✅ **Leapfrog** · `TEXT_LEAPFROG` · warp — Letters hop over their neighbors in an arc. → TEXT_MOVES › Leapfrog
16. ✅ **Ferris Wheel** · `TEXT_FERRIS` · warp — Letters ride around a wheel and return to the line. → TEXT_MOVES › Ferris wheel
17. ✅ **Pop Rocks** · `TEXT_POP_ROCKS` · warp — Letters twitch and jump randomly like popping candy. → TEXT_MOVES › Pop rocks
18. ✅ **Slinky Stairs** · `TEXT_SLINKY` · warp — Letters step down in a rolling slinky motion. → TEXT_MOVES › Slinky stairs
19. ✅ **Chain Reaction** · `TEXT_CHAIN_REACTION` · warp — One letter kicks off a chain of knocks along the word. → TEXT_MOVES › Chain reaction
20. ✅ **Gravity Drop & Stack** · `TEXT_GRAVITY_STACK` · warp — Letters fall from above and pile up at the baseline. → was there: TEXT_DROP

## Appearing and disappearing
21. ✅ **Ink Spread In** · `TEXT_INK_SPREAD_IN` · mask — Letters bloom out of a drop of ink. → TEXT_REVEAL
22. ✅ **Flash Print** · `TEXT_FLASH_PRINT` · mask — Letters flash white and reveal as a crisp print. → TEXT_REVEAL › Flash print
23. ✅ **Burn In** · `TEXT_BURN_IN` · mask — Letters char into view with glowing edges. → TEXT_REVEAL › Burn in
24. ✅ **Ice Over** · `TEXT_ICE_OVER` · mask — Frost creeps across the letters to freeze them. → TEXT_REVEAL › Ice over
25. ✅ **Sand Write** · `TEXT_SAND_WRITE` · mask — Letters are drawn as by a finger in sand. → TEXT_REVEAL › Sand write
26. ✅ **Smoke Away** · `TEXT_SMOKE_AWAY` · mask — Letters turn to smoke and drift upward. → TEXT_REVEAL › Smoke
27. ✅ **Paint Roller** · `TEXT_ROLLER_IN` · mask — A roller sweeps over and fills the letters. → TEXT_REVEAL › Paint roller
28. ✅ **Domino In** · `TEXT_DOMINO_IN` · warp — Letters tip over upright one after another. → TEXT_ENTER › Domino in
29. ✅ **Pixel Assemble** · `TEXT_PIXEL_ASSEMBLE` · warp — Each letter builds from flying pixel blocks. → TEXT_REVEAL › Pixel blocks
30. ✅ **Shatter Out** · `TEXT_SHATTER_OUT` · warp — Letters crack and fall as shards. → close to it, was there: TEXT_FALL_APART (whole letters, no shards)
31. ✅ **Wind Blow Out** · `TEXT_WIND_OUT` · warp — Letters are blown away in a stream of fragments. → TEXT_ENTER › Wind blow
32. ✅ **Vacuum Suck** · `TEXT_VACUUM` · warp — Letters are pulled into a point and vanish. → TEXT_ENTER
33. ✅ **Blink Pop** · `TEXT_BLINK_POP` · warp — Letters blink on and off in a random sequence. → TEXT_ENTER › Blink pop
34. ✅ **Laser Scribe** · `TEXT_LASER_SCRIBE` · mask — A bright dot traces and burns each letter. → TEXT_REVEAL › Laser scribe
35. ✅ **Curtain Rise** · `TEXT_CURTAIN_RISE` · mask — A curtain over the letters rises to expose them. → TEXT_REVEAL › Curtain
36. ✅ **Peel Off** · `TEXT_PEEL_OFF` · warp — Letters peel away like stickers. → TEXT_ENTER › Peel off
37. ✅ **Trapdoor Drop** · `TEXT_TRAPDOOR` · warp — Letters fall through the floor hatch by hatch. → TEXT_ENTER › Trapdoor
38. ✅ **Crowd Chant Build** · `TEXT_CHANT_BUILD` · warp — Letters grow in size one at a time with a thump. → TEXT_ENTER › Chant build

## Color and light on letters
39. ✅ **Gold Foil Sweep** · `TEXT_GOLD_SWEEP` · recolor — A bright foil band glides over metallic letters. → TEXT_FILL › Gold foil
40. ✅ **Chrome Roll** · `TEXT_CHROME_ROLL` · recolor — Reflections scroll vertically across chrome letters. → TEXT_FILL › Chrome
41. ✅ **Glass Letters** · `TEXT_GLASS` · recolor — Translucent letters with bright edge highlights. → TEXT_FILL › Glass
42. ✅ **Gradient Cycle** · `TEXT_GRADIENT_CYCLE` · recolor — A multi-color gradient slides through the letters. → TEXT_GRADIENT › Sliding colors
43. ✅ **Per-Letter Hue** · `TEXT_HUE_LETTERS` · recolor — Each letter has its own hue that rotates over time. → TEXT_RAINBOW › Own hue per letter
44. ✅ **Neon Sign Break** · `TEXT_NEON_BREAK` · recolor — Some letters flicker and die like a broken sign. → TEXT_FLICKER › Sign breaks
45. ✅ **Candy Cane Stripes** · `TEXT_CANDY_STRIPES` · recolor — Diagonal red-and-white stripes scroll across letters. → TEXT_FILL
46. ✅ **Lava Letters** · `TEXT_LAVA` · recolor — Molten orange cracks pulse inside dark letters. → TEXT_FILL › Lava
47. ✅ **Galaxy Fill** · `TEXT_GALAXY_FILL` · recolor — Stars and nebula fill the letters. → TEXT_FILL › Galaxy
48. ✅ **Water Fill** · `TEXT_WATER_FILL` · mask — A liquid line rises inside the letters, sloshing. → TEXT_FILL › Water
49. ✅ **Lightning Letters** · `TEXT_LIGHTNING` · draw — Electric arcs jump across and between letters. → TEXT_EXTRAS
50. ✅ **Pastel Pulse** · `TEXT_PASTEL_PULSE` · recolor — Soft colors fade in and out per letter. → TEXT_FILL › Pastel pulse
51. ✅ **Holographic Text** · `TEXT_HOLO` · recolor — Rainbow sheen that shifts like a hologram sticker. → TEXT_FILL › Hologram
52. ✅ **Rust Over** · `TEXT_RUST` · recolor — Rust spots spread slowly across the letters. → TEXT_FILL › Rust
53. ✅ **Shadow Chase** · `TEXT_SHADOW_CHASE` · draw — A shadow runs around each letter's outline. → TEXT_EXTRAS › Shadow chase
54. ✅ **Underlit Letters** · `TEXT_UNDERLIT` · draw — A glow below the letters like a footlight. → TEXT_EXTRAS › Underlight
55. ✅ **Outline Draw** · `TEXT_OUTLINE_DRAW` · draw — Only an outline draws itself around each letter, then fills. → TEXT_WRITE › Outline, then filled
56. ✅ **Ticker Light Bulbs** · `TEXT_BULBS` · draw — Letters made of marquee bulbs that chase. → TEXT_EXTRAS › Marquee bulbs

## Structure and layout
57. ✅ **Stretch Justify** · `TEXT_STRETCH_JUSTIFY` · warp — Spacing breathes between letters, keeping a fixed width. → TEXT_TRACKING › Pushed apart
58. ✅ **Case Flip** · `TEXT_CASE_FLIP` · warp — Letters flip between upper and lower case in a wave. → TEXT_MOVES › Case flip
59. ✅ **Font Cycle** · `TEXT_FONT_CYCLE` · warp — Letters step through different weights in a ripple. → TEXT_MOVES › Font ripple
60. ✅ **Mirror Word** · `TEXT_MIRROR_WORD` · warp — The word reflects below with a wavering mirror. → TEXT_EXTRAS › Mirror word
61. ✅ **Letter Orbit Pairs** · `TEXT_PAIR_ORBIT` · warp — Neighboring letters orbit each other. → TEXT_MOVES › Pair orbit
62. ✅ **Word Stack Drop** · `TEXT_WORD_STACK` · warp — Words drop onto each other in a stack. → TEXT_ENTER › Word stack
63. ✅ **Karaoke Bounce Ball** · `TEXT_BOUNCE_BALL` · draw — A ball bounces from letter to letter. → TEXT_EXTRAS › Bouncing ball
64. ✅ **Subtitle Burn** · `TEXT_SUBTITLE_BURN` · draw — Words highlight in turn like captions. → TEXT_EXTRAS › Caption words
65. ✅ **Redacted Reveal** · `TEXT_REDACTED` · mask — Black bars wipe away to show the letters. → TEXT_REVEAL › Redacted
66. ✅ **Ransom Reshuffle** · `TEXT_RANSOM_SHUFFLE` · warp — Letters change cut-out styles on each beat. → TEXT_RANSOM › Reshuffled on the beat
67. ✅ **Scroll Wheel Letters** · `TEXT_ODOMETER` · warp — Letters roll vertically like an odometer. → TEXT_SLOT › Odometer
68. ✅ **Cursor Blink Erase** · `TEXT_CURSOR_ERASE` · mask — A cursor deletes the word letter by letter. → TEXT_TYPE › Cursor erases it
69. ✅ **Stencil Spray** · `TEXT_STENCIL` · mask — Letters are sprayed through a stencil with overspray. → TEXT_REVEAL › Stencil spray
70. ✅ **Depth Tunnel Text** · `TEXT_DEPTH_TUNNEL` · warp — Copies of the word recede into a tunnel behind it. → TEXT_EXTRAS › Depth tunnel
