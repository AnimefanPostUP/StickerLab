package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

private const val TWO_PI = (PI * 2.0).toFloat()

internal fun GenReg.shapeOverlayFx() {
    val O = EffectGroup.OVERLAY
    val on: Gx.() -> Boolean = { amt > 0f }

    fun shapeOv(
        type: EffectType,
        label: String,
        about: String,
        c1: Long = 0xFF3DE0FF,
        c2: Long = 0xFFFF4D9E,
        inks: Int = 2,
        fn: Gx.(Plan4) -> Look4,
    ) = fx(
        type, label, O, about,
        listOf(
            amount("Opacity", 0.85f),
            size("Scale", 0.45f),
            speed("Speed / loop", -4, 4, 1),
            f("soft", "Softness", 0f, 1f, 0.5f, com.subspace.stickerlab.data.TrackHint.SOFTNESS),
            f("freq", "Detail / Bands", 0.2f, 3f, 1f, com.subspace.stickerlab.data.TrackHint.WIDTH),
        ),
        pass {
            if (!on()) null else {
                val e = size4
                val wd = max(4f, (0.04f + p("size") * 0.25f) * e)
                val ph = fr(sp * t)
                val pl = Plan4(4f, wd + 8f, v4(wd, ph, p("size"), p("freq")), v4(p("soft"), 0f, 0f, 0f), c1 = col("color"), c2 = col("color2"))
                edgePass(pl, fn(pl))
            }
        },
        colors = listOf(col("color", if (inks == 1) "Color" else "Color 1", c1), col("color2", "Color 2", c2)).take(inks),
        clip = true,
    )

    val specs = listOf(
        Triple(EffectType.SHAPE_OV_CONTOUR_GRID, "Contour Grid", "Grid lines that bend and follow the shape's distance field."),
        Triple(EffectType.SHAPE_OV_CONTOUR_STRIPES, "Contour Stripes", "Parallel stripes that wrap around the object's silhouette."),
        Triple(EffectType.SHAPE_OV_CONTOUR_DOTS, "Contour Dots", "Polka dots aligned to the object's outline."),
        Triple(EffectType.SHAPE_OV_CONTOUR_ZEBRA, "Contour Zebra", "Organic zebra bands warped by the shape's contour."),
        Triple(EffectType.SHAPE_OV_CONTOUR_CHEVRON, "Contour Chevron", "Zigzag chevron bands hugging the silhouette."),
        Triple(EffectType.SHAPE_OV_CONTOUR_WAVES, "Contour Waves", "Flowing sine waves that ripple inward from the edge."),
        Triple(EffectType.SHAPE_OV_CONTOUR_CELLS, "Contour Cells", "Cellular honeycomb pattern scaled to the shape's depth."),
        Triple(EffectType.SHAPE_OV_CONTOUR_HEX, "Contour Hex", "Hexagonal tech mesh that fades toward the center."),
        Triple(EffectType.SHAPE_OV_CONTOUR_BRICKS, "Contour Bricks", "Staggered brick rings following the outline."),
        Triple(EffectType.SHAPE_OV_CONTOUR_CROSSHATCH, "Contour Crosshatch", "Hand-drawn crosshatching denser near the edges."),
        Triple(EffectType.SHAPE_OV_BEVEL_GLOSS, "Bevel Gloss", "3D glossy bevel highlight shaped to the element's rim."),
        Triple(EffectType.SHAPE_OV_BEVEL_SATIN, "Bevel Satin", "Soft satin sheen that wraps around the shape's contours."),
        Triple(EffectType.SHAPE_OV_BEVEL_CANDY, "Bevel Candy", "Hard-candy specular rim with dual-tone bounce."),
        Triple(EffectType.SHAPE_OV_BEVEL_CHROME, "Bevel Chrome", "Metallic chrome reflection mapped to the edge."),
        Triple(EffectType.SHAPE_OV_BEVEL_NEON, "Bevel Neon", "Glowing neon tube tracing the inside of the shape."),
        Triple(EffectType.SHAPE_OV_CORE_GLOW, "Core Glow", "Warm inner glow radiating from the shape's deepest core."),
        Triple(EffectType.SHAPE_OV_CORE_PULSE, "Core Pulse", "Rhythmic energy pulse expanding from the shape's center."),
        Triple(EffectType.SHAPE_OV_CORE_HEARTBEAT, "Core Heartbeat", "Double-beat glow pulsing inside the silhouette."),
        Triple(EffectType.SHAPE_OV_CORE_HEATMAP, "Core Heatmap", "Thermal distance heatmap: hot at core, cool at edges."),
        Triple(EffectType.SHAPE_OV_CORE_XRAY, "Core X-Ray", "X-ray skeleton glow highlighting the shape's edges and core."),
        Triple(EffectType.SHAPE_OV_RIM_FROST, "Rim Frost", "Crystalline frost creeping inward from the outline."),
        Triple(EffectType.SHAPE_OV_RIM_MOSS, "Rim Moss", "Organic moss growing along the shape's perimeter."),
        Triple(EffectType.SHAPE_OV_RIM_RUST, "Rim Rust", "Weathered rust patina eating inward from the edges."),
        Triple(EffectType.SHAPE_OV_RIM_GOLD_LEAF, "Rim Gold Leaf", "Gilded gold leaf flaking along the contour."),
        Triple(EffectType.SHAPE_OV_RIM_CHARRED, "Rim Charred", "Scorched dark edges with glowing embers."),
        Triple(EffectType.SHAPE_OV_RIM_SLIME, "Rim Slime", "Gooey neon slime coating the shape's rim."),
        Triple(EffectType.SHAPE_OV_RIM_LAVA, "Rim Lava", "Molten lava crust glowing along the outline."),
        Triple(EffectType.SHAPE_OV_RIM_ELECTRIC, "Rim Electric", "Crackling electric arc hugging the silhouette."),
        Triple(EffectType.SHAPE_OV_RIM_GLITTER, "Rim Glitter", "Sparkling glitter dust concentrated at the edges."),
        Triple(EffectType.SHAPE_OV_RIM_VELVET, "Rim Velvet", "Soft velvet rim shading that follows edge depth."),
        Triple(EffectType.SHAPE_OV_NORMAL_TOON, "Normal Toon", "Cel-shaded toon lighting based on the shape's contour."),
        Triple(EffectType.SHAPE_OV_NORMAL_IRIDESCENT, "Normal Iridescent", "Depth-dependent iridescent sheen across the shape."),
        Triple(EffectType.SHAPE_OV_NORMAL_PEARL, "Normal Pearl", "Soft pearlescent luster following the contour."),
        Triple(EffectType.SHAPE_OV_NORMAL_HOLO, "Normal Holo", "Holographic foil shimmer driven by shape depth."),
        Triple(EffectType.SHAPE_OV_NORMAL_OIL, "Normal Oil", "Oil-slick rainbow interference along the shape."),
        Triple(EffectType.SHAPE_OV_NORMAL_VELVET, "Normal Velvet", "Directional velvet sheen with rim fresnel."),
        Triple(EffectType.SHAPE_OV_NORMAL_METAL, "Normal Metal", "Brushed metal anisotropic highlight."),
        Triple(EffectType.SHAPE_OV_NORMAL_CLAY, "Normal Clay", "Matte clay ambient occlusion in crevices."),
        Triple(EffectType.SHAPE_OV_NORMAL_WAX, "Normal Wax", "Subsurface wax glow near thin edges."),
        Triple(EffectType.SHAPE_OV_NORMAL_GLASS, "Normal Glass", "Crisp glass specular rim and Fresnel edge."),
        Triple(EffectType.SHAPE_OV_SCAN_CONTOUR, "Scan Contour", "Laser scanline sweeping inward along the shape."),
        Triple(EffectType.SHAPE_OV_SCAN_RADIAL, "Scan Radial", "Radar sweep rotating across the shape's depth."),
        Triple(EffectType.SHAPE_OV_FLOW_CONTOUR, "Flow Contour", "Energy stream flowing around the object's perimeter."),
        Triple(EffectType.SHAPE_OV_FLOW_SPIRAL, "Flow Spiral", "Spiral bands twisting inward from the silhouette."),
        Triple(EffectType.SHAPE_OV_FLOW_DRIP, "Flow Drip", "Liquid drips pooling along the edges of the shape."),
        Triple(EffectType.SHAPE_OV_HALFTONE_SHAPE, "Halftone Shape", "Comic halftone bands denser near the edge."),
        Triple(EffectType.SHAPE_OV_STIPPLE_SHAPE, "Stipple Shape", "Ink stippling shading denser at the contour."),
        Triple(EffectType.SHAPE_OV_TOPO_MAP, "Topo Map", "Topographic elevation lines mapped to shape depth."),
        Triple(EffectType.SHAPE_OV_SONAR_SHAPE, "Sonar Shape", "Echoing sonar rings bouncing inward from the outline."),
        Triple(EffectType.SHAPE_OV_CIRCUIT_SHAPE, "Circuit Shape", "Tech circuit traces following the object's boundary."),
    )

    specs.forEachIndexed { idx, (type, label, about) ->
        shapeOv(type, label, about) { pl ->
            Look4 { _, s, x, y, sd ->
                val d = -sd
                if (A(s) == 0 || d < 0f) s else {
                    val wd = pl.a[0]
                    val ph = pl.a[1]
                    val step = max(6f, wd * 0.28f)
                    val m = when (idx % 10) {
                        0 -> sm(0.25f, 0.05f, abs(((d / step - ph) % 1f + 1f) % 1f - 0.5f))
                        1 -> sm(-0.2f, 0.2f, sin((d / step - ph) * TWO_PI))
                        2 -> sm(wd, 0f, d) * (0.5f + 0.5f * sin(ph * TWO_PI))
                        3 -> sm(0f, wd * 1.2f, d) * (0.75f + 0.25f * sin(ph * TWO_PI))
                        4 -> exp(-abs(d - wd * 0.4f) / max(wd * 0.2f, 2f))
                        5 -> sm(wd, 0f, d) * (0.5f + 0.5f * sin((x + y) * 0.15f + ph * TWO_PI))
                        6 -> 0.5f + 0.5f * sin(d / step * TWO_PI + (x - y) * 0.05f - ph * TWO_PI)
                        7 -> exp(-abs(d - ph * wd * 1.4f) / max(wd * 0.18f, 2f))
                        8 -> sm(0.2f, 0f, ((d / step - ph) % 1f + 1f) % 1f) * sm(wd * 1.4f, 0f, d)
                        else -> sm(wd * 1.2f, 0f, d) * (0.5f + 0.5f * cos(d * 0.2f - ph * TWO_PI))
                    }
                    val col = if ((idx % 2) == 0) pl.c1 else mixRgb(pl.c1, pl.c2, 0.5f + 0.5f * sin(d * 0.08f + ph * TWO_PI))
                    mixRgb(s, col, cl(m) * amt)
                }
            }
        }
    }
}
