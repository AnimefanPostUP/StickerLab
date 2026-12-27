# 10 · Node list

[← Effects, motions and particles](09-effect-list.md) · [Guide](README.md)

All 114 nodes, as in the *Add node* menu. Each has a longer help text behind its **?** in the app. How the
node system works inside: [node-system.md](../node-system.md).

## Input (15)

| Node | What it does |
|---|---|
| **Element** | The element this effect is on: its picture and its color and alpha here. |
| **Picture** | Another element's picture as a texture, laid over this element's box. |
| **Depth** | How far away what is at this pixel is: 0 = near, 1 = far. |
| **Element motion** | How the element moved: by how much, how fast, which way, its spin and growth. |
| **Texture coordinate** | Where this pixel is. |
| **Time** | The loop time: 0 at the start, 1 at the end (use whole multiples to stay seamless). |
| **Loop wave** | A value that goes from Min to Max and back a whole number of times per loop: always seamless. |
| **Value** | A number. |
| **RGB** | A color. |
| **Element info** | Facts about the element: position, size, rotation, scale, opacity, its number in the scene, and a random number of its own. |
| **Vector** | A vector of 2, 3 or 4 values. |
| **Random value** | A random number between Min and Max: the same all over, new for each Seed (and each element). |
| **Bone data** | A bone of this element's rig (Edit bones) as it is now, following the element's Bones effect. |
| **Particle system** | A particle system of the scene (pick it on the card). |
| **Particle data** | One particle of a particle system (pick it on the card), the same for the whole image. |

## Output (3)

| Node | What it does |
|---|---|
| **Depth output** | Draws into the scene's depth picture, which the camera's depth effects and Depth nodes read; no pixels are drawn. |
| **Output** | The effect's result: the color (with its alpha) drawn where the element is; Alpha, if linked, replaces the alpha. |
| **Preview** | Shows what is linked into it alone, as the effect's result (tap any output's socket to make one there). |

## Special (10)

| Node | What it does |
|---|---|
| **Trail** | Leaves the image behind: what it showed the frame before, moved, grown, turned, blurred and faded, with the image on top. |
| **Buffer write** | Keeps the image it gets, under a name, for the next frame: a Buffer read node of this name gives it there. |
| **Buffer read** | What the Buffer write node of this name kept in the frame before, where it was in the frame. |
| **Grab pass** | Stores the image it gets under a name, for Grab texture nodes anywhere in the scene: other effects, other elements, the camera. *From* can also take the picture as it was before this Node effect: the element alone or everything drawn before. |
| **Grab texture** | The image a Grab pass of this name stored, as a texture. |
| **Effect stack** | Runs effects on an image, in order, as an element's effects run on it (Glow, Outline, Pixelate…). |
| **Motion stack** | Motions (as in the Motion tab) run on a vector each frame; also gives them as a matrix for Transform matrix nodes. |
| **Repeat** | Draws the whole node effect Count times, each pass over the ones before. |
| **Shader** | A GLSL (Shadertoy) or HLSL shader. |
| **Code function** | One function written in GLSL or HLSL: its parameters are the inputs, its result the output. |

## Texture (29)

| Node | What it does |
|---|---|
| **Noise texture** | Smooth fractal noise. |
| **Voronoi texture** | Cells around random points. |
| **Wave texture** | Bands or rings. |
| **Gradient texture** | A ramp from 0 to 1 along the vector (as Blender's: linear goes along x from 0 to 1 of UV). |
| **Checker texture** | A checkerboard of two colors. |
| **Brick texture** | Rows of bricks with mortar; each brick a random mix of the two colors. |
| **Magic texture** | Swirly psychedelic colors (Depth: how many folds). |
| **White noise** | A random value for every point of the vector (snap the vector for blocks). |
| **Sample image** | Reads an image at the vector's place (UV: 0..1 over the element's box; move or scale the vector to move the image). |
| **Perlin noise** | Gradient noise: soft hills, turbulence (creases) or sharp ridges. |
| **Curl noise** | A swirling current that never piles up, like smoke or water. |
| **Cell noise** | Layers of cells: bubbles, cracks, crystals or a mosaic. |
| **Marble texture** | Noise folded by noise: marble veins, billowing clouds or silk. |
| **Block noise** | A random value per block. |
| **Glitch lines** | Bars of random height, some of them on. |
| **Scatter** | Shapes strewn at random places. |
| **Wood texture** | Year rings or long boards, with fine grain. |
| **Caustics** | The net of light on the bottom of a pool, moving seamlessly over the loop. |
| **Ripples** | Waves from several points running through each other. |
| **Hexagons** | A honeycomb. |
| **Triangles** | Triangles side by side, pointing up and down by turns. |
| **Truchet tiles** | Randomly turned tiles that join into endless curves, a maze or blobs. |
| **Weave** | Woven bands over and under each other. |
| **Dot grid** | Shapes in rows. |
| **Stripes** | Straight, zigzag, wavy or stepped stripes at any angle. |
| **Spiral** | Arms winding out from the middle. |
| **Rays** | Rays from the middle. |
| **Fish scales** | Overlapping round scales. |
| **Shape** | One shape and how far everything is from it. |

## Color (18)

| Node | What it does |
|---|---|
| **Mix color** | Blends B onto A with a blend mode, by Factor (Alpha: B's alpha too). |
| **Alpha over** | The foreground over the background, by its alpha (Factor scales it). |
| **Set alpha** | The color with this alpha (Multiply: its own alpha times this one). |
| **Mask** | Shows the color only where the mask is: by the mask's shape (alpha), brightness or one of its channels. |
| **Hue / saturation / value** | Turns the hue (0.5 = as is), scales saturation and value. |
| **Bright / contrast** | Brighter or darker, more or less contrast. |
| **Gamma** | Brightens (below 1) or darkens (above 1) the middle tones. |
| **Invert** | The negative of the color. |
| **RGB to BW** | How bright the color is. |
| **Posterize** | Few levels per channel. |
| **Color ramp** | The color at Factor along a gradient of stops (tap the bar to edit). |
| **Color key** | Cuts a picked color out (green screen, a white background). |
| **RGB curves** | Tones through curves you draw: all channels together, then red, green and blue. |
| **Color balance** | Tints the shadows, midtones and highlights each on their own (mid gray = unchanged). |
| **Replace color** | Swaps one color for another. |
| **Dither** | Few color steps, the in-betweens made of a pattern (retro pixel art). |
| **Exposure** | Brighter or darker by stops (each doubles or halves the light). |
| **Blackbody** | The color of light glowing at a temperature (kelvin): candle ~1900, daylight ~6500. |

## Converter (16)

| Node | What it does |
|---|---|
| **Math** | A math operation on numbers. |
| **Vector math** | A math operation on vectors. |
| **Map range** | Maps a value from one range to another. |
| **Normalize** | Makes any value fill 0 to 1 (or To min to To max): after every change its lowest and highest value over the whole loop are sampled and used as its range. |
| **Clamp** | Keeps a value between Min and Max. |
| **Mix value** | Between A and B by Factor. |
| **Mix vector** | Between vectors A and B by Factor. |
| **Separate color** | A color's channels (RGB or HSV) and alpha. |
| **Combine color** | A color from its channels (RGB or HSV) and alpha. |
| **Separate XYZ** | A vector's parts; W for vectors of 4 values and colors (their alpha). |
| **Combine XYZ** | A vector of 2, 3 or 4 values from its parts. |
| **Float curve** | A value through a curve you draw on the card (tap: add a point, drag: move, double tap: remove). |
| **Swizzle** | A vector made of the values of a color or vector in any order; also its hue, saturation, value or brightness, 0 or 1. Shows 2 values, or as many as go in. |
| **Switch** | B where Switch is on (over 0.5), else A. |
| **Compare** | 1 where A and B compare so, else 0 (Equal: within Epsilon). |
| **Boolean math** | Logic on values read as on (over 0.5) or off: 1 or 0. |

## Vector (8)

| Node | What it does |
|---|---|
| **Normalize range (vector)** | Makes the x, y and z of any vector fill 0 to 1 (or To min to To max): after every change their lowest and highest values over the whole loop are sampled and used as the range. |
| **Mapping** | Moves, turns (degrees) and scales a vector (Texture: the inverse, so the texture moves that way). |
| **Vector rotate** | Turns a vector about a center (degrees). |
| **Polar** | To polar: x = angle (0..1 around), y = distance from the center. |
| **Kaleidoscope** | Folds the plane into mirrored slices around the center. |
| **Tile** | Repeats the vector's 0..1 square Count times (Mirror: every other one flipped). |
| **Twirl** | Twists the vector around the center, most in the middle, not at all past Radius. |
| **Transform matrix** | Moves, turns and scales a vector by a matrix (from a Motion stack); Invert undoes it (for texture coordinates). |

## Filter (12)

| Node | What it does |
|---|---|
| **Blur** | Blurs an image (Size: 1 = the element's size; X / Y: per direction). |
| **Bake** | Turns a color into an image, so it can be read anywhere (Sample image, Filter, Blur…). |
| **Displace** | Pushes the image around by another one (Map; Strength in element units). |
| **Filter** | 3 × 3 filters: edges (Sobel, Laplace), sharpen, emboss, soften. |
| **Pixelate** | An image in square blocks (Size: 1 = the element's size). |
| **Dilate / erode** | Grows (dilate) or shrinks (erode) the image's shape by Distance (1 = the element's size). |
| **Glare / bloom** | Light spilling from the bright parts: a soft bloom, star streaks or both. |
| **Directional blur** | Smears the image along a direction (speed lines), away from a point (zoom, impact) or around it (spin). |
| **Lens distortion** | Fisheye bulge (+) or pinch (−) with color fringes. |
| **Relief light** | Lights a surface whose height is the brightness of Height (any noise or picture): embossed, glossy, wet. |
| **Median / Kuwahara** | Smooths away noise but keeps edges: Median removes specks; Kuwahara makes flat brush strokes, a painted look. |
| **Edge distance** | How far each pixel is from the edge of a picture's shape. |

## Layout (3)

| Node | What it does |
|---|---|
| **Jump in** | Sends what is linked to it, without a wire, to every Jump out of the same name. |
| **Jump out** | Gives what the Jump in of the same name gets (a link without a long wire). |
| **Joint** | A dot a wire runs through, to tidy or branch it (Reroute, Junction). |

[← Back to the guide](README.md)
