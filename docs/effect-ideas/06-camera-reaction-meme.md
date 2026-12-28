# Effect ideas 06 — Camera, Reactions and Meme (EffectGroup.CAMERA, EffectGroup.REACTION, EffectGroup.MEME)

70 camera effects, 70 reaction effects and 60 meme effects. Format: **Title** · `ENUM_NAME` · kernel kind — what it does.

# Camera (70)

## Camera moves
1. ✅ **Crane Up** · `CRANE_UP` · warp — A smooth rising shot with the horizon dropping and perspective growing.
2. ✅ **Crane Down** · `CRANE_DOWN` · warp — The camera descends toward the element.
3. ✅ **Orbit Shot** · `ORBIT_SHOT` · warp — A slow circling move with parallax skew.
4. ✅ **Push In Slow** · `PUSH_IN_SLOW` · warp — Slow zoom with a very slight drift.
5. ✅ **Pull Back Reveal** · `PULL_BACK_REVEAL` · warp — Wide-out zoom revealing more of the surroundings.
6. ✅ **Truck Left Right** · `TRUCK_SHOT` · warp — A lateral glide with a small rotation.
7. ✅ **Pedestal Rise** · `PEDESTAL_RISE` · warp — A straight upward slide with no tilt.
8. ✅ **Tilt Up Reveal** · `TILT_UP_REVEAL` · warp — The camera tips up; perspective stretches the top.
9. ✅ **Pan and Scan** · `PAN_AND_SCAN` · warp — A crop window drifting across the element.
10. ✅ **Rack Zoom** · `RACK_ZOOM` · warp — A fast zoom in followed by a slow settle back.
11. ✅ **Hitchcock Zoom** · `HITCHCOCK_ZOOM` · warp — A dolly-in and zoom-out combination for the vertigo effect.
12. ✅ **Snap Zoom Punch** · `SNAP_ZOOM_PUNCH` · warp — A sudden zoom in on a beat that settles fast.
13. ✅ **Roll Reveal** · `ROLL_REVEAL` · warp — A slow rotation of the frame around its center.
14. ✅ **Dutch Tilt Hold** · `DUTCH_HOLD` · warp — A fixed rotated frame that breathes.
15. ✅ **Handheld Run** · `HANDHELD_RUN` · warp — Bouncy chaotic shake as if running.
16. ✅ **Steadicam Float** · `STEADICAM_FLOAT` · warp — Smooth gliding with slight sway.
17. ✅ **Drone Rise Spin** · `DRONE_RISE_SPIN` · warp — Rotating lift-off with a growing field of view.
18. ✅ **Dolly Slide Parallax** · `DOLLY_PARALLAX` · warp — Foreground and background shift at different speeds.
19. ✅ **Shoulder Cam** · `SHOULDER_CAM` · warp — A breathing, slightly rolling documentary-style shake.
20. ✅ **Car Mount Rumble** · `CAR_RUMBLE` · warp — Fine vertical vibration with road-bump jolts.
21. ✅ **Gimbal Whip** · `GIMBAL_WHIP` · warp — A quick turn that overshoots and corrects.
22. ✅ **Slingshot Cam** · `SLINGSHOT_CAM` · warp — Pulls back, then flings forward past the target.
23. ✅ **Roller Coaster Dip** · `COASTER_DIP` · warp — A fast vertical swoop with a zoom pulse.
24. ✅ **Swing Cam** · `SWING_CAM` · warp — A pendulum-like arc across the scene.
25. ✅ **Underwater Drift** · `UNDERWATER_DRIFT` · warp — A slow floaty movement with gentle roll.
26. ✅ **Falling Cam** · `FALLING_CAM` · warp — A tumbling, accelerating drop with growing blur.
27. ✅ **Pinhole Wiggle** · `PINHOLE_WIGGLE` · warp — A small off-center shake with a vignette.
28. ✅ **Stop-Motion Jitter** · `STOPMOTION_JITTER` · warp — The frame moves in choppy steps with tiny offsets.
29. ✅ **Time Slice Bullet** · `BULLET_TIME` · warp — A fast orbit around a frozen element.
30. ✅ **Vertigo Spiral** · `VERTIGO_SPIRAL` · warp — A spiral-in zoom with rotation.

## Lens and focus
31. ✅ **Rack Focus Bounce** · `RACK_FOCUS_BOUNCE` · pass — Focus alternates between near and far areas.
32. ✅ **Soft Focus Bloom Pull** · `SOFTFOCUS_PULL` · pass — A dreamy blur that sharpens on cue.
33. ✅ **Macro Depth** · `MACRO_DEPTH` · pass — Very shallow depth of field with strong blur.
34. ✅ **Tilt Shift Miniature** · `TILTSHIFT_MINI` · pass — Blurred top and bottom bands that sweep.
35. ✅ **Swirly Bokeh Lens** · `SWIRLY_BOKEH` · pass — Edge blur twisted into a spinning swirl.
36. ✅ **Cat Eye Bokeh** · `CATEYE_BOKEH` · pass — Out-of-focus lights shaped like lens-clipped ellipses.
37. ✅ **Anamorphic Streaks Blue** · `ANAMORPHIC_STREAKS` · pass — Horizontal blue flares from bright points.
38. ✅ **Starfilter Lens** · `STARFILTER` · pass — Bright points get cross-shaped spikes.
39. ✅ **Diffusion Filter** · `DIFFUSION_FILTER` · pass — Glow halos around highlights with softened contrast.
40. ✅ **Pro-Mist Bloom** · `PROMIST_BLOOM` · pass — Gentle milky glow with a low-contrast feel.
41. ✅ **Vintage Lens Swirl** · `VINTAGE_SWIRL` · pass — Edge sharpness drops with subtle swirl.
42. ✅ **Chromatic Edge Pull** · `CHROMA_EDGE_PULL` · pass — Edge color fringes growing toward corners.
43. ✅ **Lens Breathing** · `LENS_BREATHING` · warp — The scene scales slightly as focus changes.
44. ✅ **Focus Hunting** · `FOCUS_HUNTING` · pass — Sharpness wavers in and out, searching for focus.
45. ✅ **Iris Pulse** · `IRIS_PULSE` · pass — Exposure and depth of field pulse with the aperture.
46. ✅ **Lens Cleaning Wipe** · `LENS_CLEAN_WIPE` · mask — A cloth wipes a smudge from the lens in an arc.
47. ✅ **Filter Spin** · `FILTER_SPIN` · recolor — A polarizer rotates, shifting reflections and sky tone.
48. ✅ **Gel Flash Rim** · `GEL_FLASH_RIM` · recolor — Edges flash with colored gel light on a beat.
49. ✅ **ND Fade** · `ND_FADE` · recolor — A graduated gray filter darkens the sky, sliding.
50. ✅ **Soft Edge Focus Ring** · `FOCUS_RING` · pass — A visible rotating focus ring with ticks near the edge.

## Capture and recording
51. ✅ **Exposure Ramp Time-Lapse** · `TIMELAPSE_RAMP` · recolor — Light shifts quickly as in day-to-night time-lapses.
52. ✅ **Slow Shutter Drag** · `SLOW_SHUTTER_DRAG` · pass — Motion trails stretch behind bright movement.
53. ✅ **Rear Curtain Flash** · `REAR_CURTAIN` · pass — Streaks first and a sharp image at the end.
54. ✅ **Strobe Photo** · `STROBE_PHOTO` · pass — Several sharp ghost copies at fixed intervals.
55. ✅ **Long Exposure Stars** · `LONG_EXPOSURE_STARS` · pass — Star trails in circles on the sky.
56. ✅ **Freeze Frame Border** · `FREEZE_BORDER` · draw — A white border and cut that holds a frame.
57. ✅ **Photo Burst Flash** · `PHOTO_BURST_FLASH` · recolor — Rapid flashes with a shutter-blade wipe.
58. ✅ **Autofocus Brackets** · `AF_BRACKETS` · draw — Green focus boxes hop between spots.
59. ✅ **Face Detect Box** · `FACE_DETECT_BOX` · draw — A yellow tracking square follows and snaps to the element.
60. ✅ **Record Pause Freeze** · `PAUSE_FREEZE` · warp — The picture holds, jitters and resumes.
61. ✅ **Rewind Scrub** · `REWIND_SCRUB` · warp — The image runs back with tracking-line noise.
62. ✅ **Fast Forward Skim** · `FASTFORWARD_SKIM` · warp — Jumpy motion with an overlaid double arrow.
63. ✅ **Slow Motion Smear** · `SLOWMO_SMEAR` · pass — The element glides from side to side, trailing a smooth smear.
64. ✅ **Bullet Freeze** · `BULLET_FREEZE` · pass — Time stops while a bullet crosses, leaving ripples in the air.
65. ✅ **Reverse Echo** · `REVERSE_ECHO` · pass — Ghost copies rewind from outside and collapse into the element.
66. ✅ **Jump Cut Pair** · `JUMP_CUT_PAIR` · warp — The framing snaps to a slightly different scale and position.
67. ✅ **Match Cut Spin** · `MATCH_CUT_SPIN` · warp — A spin that ends where the next section starts.
68. ✅ **Split Diopter Blur** · `DIOPTER_BLUR` · pass — A soft diagonal boundary with sharp and blurred sides.
69. ✅ **Selfie Stick Sway** · `SELFIE_STICK_SWAY` · warp — A close-up wobbling in a small circle.
70. ✅ **Body Cam Pulse** · `BODYCAM_PULSE` · warp — Breathing bob with periodic bumps and a wide lens.

# Reactions (70)

## Emotion overlays
1. ✅ **Shocked Jaw Drop** · `SHOCK_JAW_DROP` · draw — The element stretches downward as lines shake out.
2. ✅ **Blushing Steam** · `BLUSH_STEAM` · draw — Pink cheeks and little steam puffs rising.
3. ✅ **Rage Veins** · `RAGE_VEINS` · draw — Red tint, throbbing marks and puff clouds.
4. ✅ **Tears of Joy Spray** · `JOY_TEARS` · draw — Streams of tears shooting sideways.
5. ✅ **Nervous Sweat Flood** · `SWEAT_FLOOD` · draw — Many drops sliding down with a shake.
6. ✅ **Heartbroken Crack** · `HEARTBREAK_CRACK` · draw — A crack runs through a heart over the element.
7. ✅ **Lovestruck Bounce** · `LOVESTRUCK_BOUNCE` · draw — Hearts rise as the element bounces.
8. ✅ **Awkward Silence** · `AWKWARD_SILENCE` · draw — Dots and a crickets-style tumbleweed pass by.
9. ✅ **Evil Grin Aura** · `EVIL_GRIN_AURA` · draw — A dark purple glow with sharp eyes flashes.
10. ✅ **Cold Shoulder Frost** · `COLD_SHOULDER_FROST` · draw — Frost creeps in from the edges with a shiver.
11. ✅ **Brain Fog** · `BRAIN_FOG` · draw — Soft clouds swirl around the element, dimming it.
12. ✅ **Eureka Spark** · `EUREKA_SPARK` · draw — A flash with radiating lines and a ringing glint.
13. ✅ **Facepalm Slap** · `FACEPALM_SLAP` · draw — A hand slaps the element with an impact star. → HAND_GAG
14. ✅ **Mic Drop Thud** · `MIC_DROP_THUD` · draw — A microphone drops, causing a shake and dust. → FLYING_PROP › Mic drop
15. ✅ **Wow Sparkle Eyes** · `WOW_SPARKLE_EYES` · draw — Big shiny glints bloom in the eyes. → ANIME_SHINE › Wow!
16. ✅ **Dead Inside** · `DEAD_INSIDE` · recolor — Color drains out and a faint gray fog settles.
17. ✅ **Overjoyed Burst** · `OVERJOYED_BURST` · draw — Radiant lines and confetti burst outward. → ACTION_BURST / EMPHASIS_LINES › Overjoyed
18. ✅ **Cringe Wince** · `CRINGE_WINCE` · warp — The element recoils in jerks with squiggles.
19. ✅ **Smug Shine** · `SMUG_SHINE` · draw — A sparkle crossing a tooth-like highlight with a smirk glint. → ANIME_SHINE › Smug glint
20. ✅ **Suspicious Eyes** · `SUSPICIOUS_EYES` · draw — A pair of sliding side-eyes drawn over the element. → was there: SHIFTY_EYES

## Gaming and social reactions
21. ✅ **Rage Quit** · `RAGE_QUIT` · draw — A controller flies off screen with red flashes. → FLYING_PROP
22. ✅ **Victory Royale** · `VICTORY_ROYALE` · draw — A gold banner and burst of confetti. → UI_POPUP › Victory
23. ✅ **You Died Fade** · `YOU_DIED` · recolor — Dark vignette and slow red text fade in.
24. ✅ **Critical Hit** · `CRITICAL_HIT` · draw — A big starburst with bold numbers rising. → ACTION_BURST › Critical!
25. ✅ **Heal Pulse Green** · `HEAL_PULSE` · draw — Green pluses rise and a soft pulse glows. → STATUS_AURA › Healing
26. ✅ **Buff Up Arrows** · `BUFF_ARROWS` · draw — Upward arrows float over a golden glow. → STATUS_AURA
27. ✅ **Debuff Drip** · `DEBUFF_DRIP` · draw — Purple drips with downward arrows. → STATUS_AURA › Debuff
28. ✅ **Stunned Stars Loop** · `STUNNED_STARS` · draw — Stars orbiting and bumping over the element. → SEEING_STARS › Stunned
29. ✅ **Respawn Beam** · `RESPAWN_BEAM` · draw — A column of light materializes the element. → was there: TELEPORT_BEAM
30. ✅ **Boss Intro Bars** · `BOSS_INTRO` · draw — Dramatic bars and a name plate slam in. → UI_POPUP › Boss intro
31. ✅ **Loading Screen Tip** · `LOADING_TIP` · draw — A bar fills along the bottom with a tip card. → UI_POPUP › Loading tip
32. ✅ **Achievement Unlock Toast** · `ACHIEVEMENT_TOAST` · draw — A toast slides in from the corner with a ding glow. → UI_POPUP
33. ✅ **Streamer Donation Pop** · `DONATION_POP` · draw — A colorful alert with floating coins. → STREAM_ALERT › Donation
34. ✅ **Chat Spam Scroll** · `CHAT_SPAM` · draw — Tiny messages rushing up a side column. → LIVE_STREAM › Chat spam
35. ✅ **Like Burst** · `LIKE_BURST` · draw — Thumbs, hearts and counters popping up from the bottom. → STATUS_AURA › Likes
36. ✅ **Share Arrow Launch** · `SHARE_LAUNCH` · draw — An arrow zips off with a trail. → FLYING_PROP › Share arrow
37. ✅ **Follow Bell Ring** · `FOLLOW_BELL` · draw — A bell shakes with sound arcs. → UI_POPUP › Follow & bell
38. ✅ **Ratio Counter** · `RATIO_COUNTER` · draw — Reply, repost and like counts racing upward. → UI_POPUP › Ratio
39. ✅ **Trending Flame Tag** · `TRENDING_FLAME` · draw — A hashtag with a rising flame mark. → STONKS › Trending
40. ✅ **Pinned Comment** · `PINNED_COMMENT` · draw — A small comment card sticks in the corner with a pin. → UI_POPUP › Pinned comment

## Mood and body language
41. ✅ **Shrug Bounce** · `SHRUG_BOUNCE` · warp — The element lifts at the shoulders and drops.
42. ✅ **Nod Yes Beat** · `NOD_YES_BEAT` · warp — A repeated vertical nod on each beat.
43. ✅ **Shake No** · `SHAKE_NO` · warp — Side-to-side head shake with snap stops.
44. ✅ **Slow Clap Pulses** · `SLOW_CLAP` · draw — Clap marks and soft pulses at an even pace. → HAND_GAG › Slow clap
45. ✅ **Hand Wave Hello** · `HAND_WAVE` · draw — A waving hand swings at a corner. → HAND_GAG › Waving hello
46. ✅ **Bow Down** · `BOW_DOWN` · warp — The element bends forward and returns.
47. ✅ **Dab Pose Snap** · `DAB_SNAP` · warp — A sudden lean with a flash.
48. ✅ **Jump for Joy** · `JUMP_JOY` · warp — Hops with stars and a big squash on landing.
49. ✅ **Collapse Slump** · `COLLAPSE_SLUMP` · warp — The element sags and slides down.
50. ✅ **Hide Behind Hands** · `HIDE_HANDS` · draw — Two hands cover the element then peek. → HAND_GAG › Hiding behind hands
51. ✅ **Peek-a-Boo** · `PEEKABOO_REACT` · warp — The element hides at the edge and pops out.
52. ✅ **Spin of Confusion** · `CONFUSED_SPIN` · warp — A wobbly turn with question marks.
53. ✅ **Chill Sway** · `CHILL_SWAY` · warp — A relaxed left-right lean with music notes.
54. ✅ **Hype Bounce Crowd** · `HYPE_CROWD` · draw — Raised hands silhouettes bouncing along the bottom. → HAND_GAG › Cheering crowd
55. ✅ **Sigh Cloud** · `SIGH_CLOUD` · draw — A puff of air leaves and the element droops. → BREATH_STREAM › Sigh; BODY_GAG › Sigh & droop
56. ✅ **Gulp Beat** · `GULP_BEAT` · warp — A swallow bulge travels down.
57. ✅ **Hiccup Jump** · `HICCUP_JUMP` · warp — Short jolts with tiny bubbles. → BODY_GAG
58. ✅ **Sneeze Burst** · `SNEEZE_BURST` · warp — A wind-up, burst and recoil with droplets. → BODY_GAG › Sneeze; BREATH_STREAM › Sneeze spray
59. ✅ **Yawn Stretch** · `YAWN_STRETCH` · warp — A slow stretch with a falling Z. → BODY_GAG › Yawn stretch
60. ✅ **Shiver Teeth** · `SHIVER_TEETH` · warp — Fast tiny shakes with frosty breath puffs. → BODY_GAG › Shivering
61. ✅ **Floating Hearts Ring** · `HEART_RING_FLOAT` · draw — Hearts orbit the element and shine. → was there: HEART_ORBIT
62. ✅ **Crying River** · `CRYING_RIVER` · draw — A stream of tears collects as a pool. → BREATH_STREAM › River of tears
63. ✅ **Rainbow Vomit Meme** · `RAINBOW_STREAM` · draw — A colorful stream arcing from the element. → BREATH_STREAM
64. ✅ **Fire Breath** · `FIRE_BREATH` · draw — A jet of flame blasts to the side. → BREATH_STREAM › Fire breath
65. ✅ **Ice Breath** · `ICE_BREATH` · draw — A cold blue cloud with frost specks. → BREATH_STREAM › Ice breath
66. ✅ **Whistle Notes** · `WHISTLE_NOTES` · draw — Little notes float away in a curve. → BREATH_STREAM › Whistling
67. ✅ **Kiss Blown Away** · `BLOWN_KISS` · draw — A heart-shaped kiss flies off with sparkles. → BREATH_STREAM › Blown kiss
68. ✅ **Wink Flash** · `WINK_FLASH` · draw — A quick sparkle and star at the eye. → ANIME_SHINE › Wink flash
69. ✅ **Glare Laser Lines** · `GLARE_LINES` · draw — Thin angry lines pointing from the eyes. → EMPHASIS_LINES › Glare
70. ✅ **Aww Cloud** · `AWW_CLOUD` · draw — Pastel hearts and a soft pink glow pulse. → STATUS_AURA › Aww

# Meme (60)

## Classic format overlays
1. ✅ **Distracted Pair** · `DISTRACTED_PAIR` · draw — Two arrows and labels that swap focus between them. → MEME_FORMAT › Look back
2. ✅ **Two Buttons Sweat** · `TWO_BUTTONS` · draw — Two big red buttons with a sweating hover. → MEME_FORMAT › Two buttons
3. ✅ **Drake Panel Flip** · `DRAKE_PANELS` · draw — Reject and approve panels sliding in. → MEME_FORMAT
4. ✅ **Galaxy Brain Ladder** · `GALAXY_BRAIN` · draw — Escalating glowing brain levels climbing upward. → MEME_FORMAT › Growing brain
5. ✅ **This Is Fine Room** · `THIS_IS_FINE` · draw — Flames creeping up the frame while a mug steams. → MEME_FORMAT › This is fine
6. ✅ **Surprised Pikachu Gap** · `SURPRISED_GAP` · warp — A held shocked zoom after a tense pause. → BODY_GAG › Shocked zoom
7. ✅ **Stonks Arrow** · `STONKS_ARROW` · draw — A jagged arrow shooting up with a chart. → STONKS
8. ✅ **Not Stonks Dip** · `NOT_STONKS` · draw — A downward arrow plunging with falling numbers. → STONKS › Not stonks
9. ✅ **Change My Mind Table** · `CHANGE_MIND_TABLE` · draw — A sign on a table and a coffee mug. → MEME_FORMAT › Change my mind
10. ✅ **Bernie Chair** · `CHAIR_PASTE` · warp — The element appears sitting small in a corner. → BODY_GAG › Sitting in the corner
11. ✅ **Woman Yelling Cat** · `YELL_CAT_SPLIT` · warp — Two sides with opposing shake and pointing lines. → SPLIT_GAG › Yelling halves
12. ✅ **Hide the Pain** · `HIDE_PAIN` · draw — A forced smile mark with trembling lines. → BODY_GAG › Hide the pain
13. ✅ **Mocking Spongebob Flip** · `MOCK_FLIP` · warp — The element tilts and jitters like sarcastic text. → BODY_GAG › Mocking wobble
14. ✅ **Expanding Brain Rings** · `EXPANDING_RINGS` · draw — Concentric glows expanding with each pulse. → PULSE_RINGS › Expanding mind
15. ✅ **Roll Safe Tap** · `ROLL_SAFE_TAP` · draw — A finger taps the temple with a lightbulb. → HAND_GAG › Tapping the temple
16. ✅ **Is This a Pigeon** · `PIGEON_LABEL` · draw — A butterfly and a label arrow wobbling. → MEME_FORMAT › Is this a…?
17. ✅ **Woman at Dinner** · `DINNER_TABLE` · draw — A ring of plates and rising voices. → MEME_FORMAT › Loud dinner
18. ✅ **Always Has Been** · `ALWAYS_HAS_BEEN` · draw — A star-field with a gun flash and a speech bubble. → MEME_FORMAT › Always has been
19. ✅ **Gru's Plan Boards** · `PLAN_BOARDS` · draw — Four panels revealing in sequence. → MEME_FORMAT › Plan boards
20. ✅ **Left Exit Swerve** · `EXIT_SWERVE` · warp — A sharp drifting turn with a skid mark. → BODY_GAG › Exit swerve

## Internet culture
21. ✅ **Loading Forever** · `LOADING_FOREVER` · draw — A stuck progress bar and spinning wheel. → CRASH_SCREEN › Loading forever
22. ✅ **404 Not Found** · `ERR_404` · draw — A glitchy error page covers the element. → CRASH_SCREEN
23. ✅ **Blue Screen Flash** · `BSOD_FLASH` · draw — A blue error screen with a sad face. → CRASH_SCREEN › Blue screen
24. ✅ **Windows XP Errors** · `XP_ERRORS` · draw — Popups multiply and fill the screen. → CRASH_SCREEN › Error windows
25. ✅ **Dial-Up Noise Bars** · `DIALUP_BARS` · draw — Colored bars that bounce with a modem handshake. → CRASH_SCREEN › Dial-up
26. ✅ **Clippy Pop** · `CLIPPY_POP` · draw — A paperclip assistant bouncing in with a tip. → UI_POPUP › Paperclip helper
27. ✅ **Cookie Banner Spam** · `COOKIE_SPAM` · draw — Banners stacking and covering the element. → UI_POPUP › Cookie banner
28. ✅ **Captcha Check** · `CAPTCHA_CHECK` · draw — A grid of tiles with selected squares. → UI_POPUP › Robot check; ROBOT_CHECK › Thinks about it first
29. ✅ **Terms Scroll** · `TERMS_SCROLL` · draw — A tiny text box scrolling endlessly. → UI_POPUP › Terms scroll
30. ✅ **Autocorrect Swap** · `AUTOCORRECT_SWAP` · draw — A word flips to a wrong one with a red underline. → UI_POPUP › Autocorrect
31. ✅ **Low Battery Panic** · `BATTERY_PANIC` · draw — A red 1% battery with a flashing warning. → UI_POPUP › Battery panic
32. ✅ **Wifi Dropped** · `WIFI_DROPPED` · draw — A dinosaur-style offline screen with dimming. → CRASH_SCREEN › Offline runner
33. ✅ **Seen at 3AM** · `SEEN_3AM` · draw — A dim phone glow and a "seen" mark. → UI_POPUP › Seen at 3 AM
34. ✅ **Typing Forever** · `TYPING_FOREVER` · draw — Three dots that start and stop. → TYPING_CURSOR › Typed and deleted
35. ✅ **Unread Count** · `UNREAD_COUNT` · draw — A badge number rising absurdly fast. → UI_POPUP › Unread count
36. ✅ **Group Chat Ping** · `GROUP_PING` · draw — Notifications stack in the corner with a shake. → UI_POPUP › Group chat ping
37. ✅ **Screenshot Flash** · `SCREENSHOT_FLASH` · draw — White flash and a shrinking thumbnail. → was there: SCREENSHOT
38. ✅ **Reply Guy Arrow** · `REPLY_ARROW` · draw — A curved arrow and quote bar pop beside the element. → UI_POPUP › Reply
39. ✅ **Cancelled Stamp** · `CANCELLED_STAMP` · draw — A big stamp slams and the image dims. → STAMP_SLAM › Cancelled
40. ✅ **Verified Glitch** · `VERIFIED_GLITCH` · draw — A check badge that jitters and disappears. → VERIFIED_CHECK › Fake, glitching

## Absurd and visual gags
41. ✅ **Deep Zoom Crunch** · `DEEP_ZOOM_CRUNCH` · warp — Zoom with growing pixelation and a loud bass pulse. → BODY_GAG › Deep zoom crunch
42. ✅ **Extreme Compression** · `EXTREME_COMPRESS` · pass — Very harsh block artifacts that worsen each beat. → was there: JPEG › Much worse
43. ✅ **Fried Emoji Rain** · `FRIED_EMOJI` · draw — Overexposed emoji dropping with a red glow. → GAG_RAIN › Fried emoji rain
44. ✅ **Surreal Eye Spam** · `EYE_SPAM` · draw — Small eyes appear all over the element. → GAG_RAIN
45. ✅ **Wide Mode** · `WIDE_MODE` · warp — The element stretches wide, then back. → BODY_GAG › Wide mode
46. ✅ **Skinny Mode** · `SKINNY_MODE` · warp — The element squeezes thin, then back. → BODY_GAG › Skinny mode
47. ✅ **Triple Vision Shuffle** · `TRIPLE_SHUFFLE` · warp — Three copies swap places like a shell game. → SPLIT_GAG
48. ✅ **Spin Cycle Laundry** · `SPIN_CYCLE` · warp — The element tumbles in a round window with suds. → SPLIT_GAG › Spin cycle
49. ✅ **Dramatic Chipmunk Zoom** · `DRAMATIC_ZOOM` · warp — A quick cut-in on the eyes with a pulse. → BODY_GAG › Dramatic zoom
50. ✅ **Sudden Jumpscare** · `SUDDEN_SCARE` · warp — A huge close zoom with a white flash and shake. → BODY_GAG › Jumpscare
51. ✅ **Cursed Smile Grow** · `CURSED_SMILE` · warp — A smile stretches slowly past realistic bounds. → BODY_GAG › Cursed smile
52. ✅ **Backrooms Hum** · `BACKROOMS_HUM` · recolor — Sickly yellow, flat lighting and a faint wall repeat.
53. ✅ **Liminal Fluorescent** · `LIMINAL_FLUORESCENT` · recolor — Empty-feeling cool light with soft hum flicker.
54. ✅ **Mandela Wobble** · `MANDELA_WOBBLE` · warp — Tiny details subtly swap between beats. → BODY_GAG › Slightly wrong
55. ✅ **Glitch Cat Toggle** · `GLITCH_TOGGLE` · warp — The element swaps between two states on every beat. → BODY_GAG › Two states
56. ✅ **Photoshop Fail** · `PHOTOSHOP_FAIL` · warp — Distorted bends in the surrounding area. → BODY_GAG › Photoshop fail
57. ✅ **Blurry Cryptid** · `BLURRY_CRYPTID` · pass — Blurry, low-resolution look with shaky handheld motion. → BODY_GAG › Blurry cryptid
58. ✅ **Found Footage Timestamp** · `FOUND_FOOTAGE` · draw — A running date stamp and a shaky night-vision look. → SECURITY_CAM › Found footage
59. ✅ **Press F Candle** · `PRESS_F` · draw — A big F, candle and floating mourning particles. → STATUS_AURA › Mourning
60. ✅ **Rickroll Beam** · `ROLL_BEAM` · draw — A rainbow beam sweeping across with a vinyl ring. → GAG_RAIN › Rainbow beam & record
