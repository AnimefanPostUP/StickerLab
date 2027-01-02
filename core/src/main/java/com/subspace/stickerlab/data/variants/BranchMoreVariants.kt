package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/**
 * Merges all branch-added effects into minimal base families based on their shared code/shader structure:
 * - 300 BG2_* -> 10 broad background-shader families
 * - 100 LENS2_* -> 12 optical-warp families
 * - 50 SHAPE_OV_* -> 5 SDF-overlay families
 * - 40 SHAKE_* -> 1 shared 2D-pose shake family
 */
internal val branchMoreVariants: List<FxFamily> by lazy {
    fun niceName(t: EffectType, prefix: String) =
        t.name.removePrefix(prefix).lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

    val bgAll = EffectType.entries.filter { it.name.startsWith("BG2_") }
    val bgFamilies = bgAll.chunked(30).map { chunk ->
        family(chunk.first(), *chunk.drop(1).map { v(niceName(it, "BG2_"), it) }.toTypedArray())
    }

    val lensAll = EffectType.entries.filter { it.name.startsWith("LENS2_") }
    val lensFamilies = listOf(
        // 1. Radial & Fisheye (15)
        lensAll.slice(0 until 15),
        // 2. Log-Polar & Space/Gravity (5)
        lensAll.slice(15 until 20),
        // 3. Fresnel & Ripples (5)
        lensAll.slice(20 until 25),
        // 4. Droplets & Beads (5)
        lensAll.slice(25 until 30),
        // 5. Cylinders, Fluted & Ribbed (10)
        lensAll.slice(30 until 40),
        // 6. Prisms (5)
        lensAll.slice(40 until 45),
        // 7. Bifocals & Magnifiers (5)
        lensAll.slice(45 until 50),
        // 8. Jewels & Crystals (5)
        lensAll.slice(50 until 55),
        // 9. Twirl, Swirl & Spiral (5)
        lensAll.slice(55 until 60),
        // 10. Waves, Water & Jelly (10)
        lensAll.slice(60 until 70),
        // 11. Funhouse, Tilt & Perspective (15)
        lensAll.slice(70 until 85),
        // 12. Compound, Mosaic, Glass & Echo (15)
        lensAll.slice(85 until 100),
    ).map { chunk ->
        family(chunk.first(), *chunk.drop(1).map { v(niceName(it, "LENS2_"), it) }.toTypedArray())
    }

    val shapeOvFamilies = listOf(
        // 1. Contour Patterns (10)
        family(
            SHAPE_OV_CONTOUR_GRID,
            v("Contour Stripes", SHAPE_OV_CONTOUR_STRIPES),
            v("Contour Dots", SHAPE_OV_CONTOUR_DOTS),
            v("Contour Zebra", SHAPE_OV_CONTOUR_ZEBRA),
            v("Contour Chevron", SHAPE_OV_CONTOUR_CHEVRON),
            v("Contour Waves", SHAPE_OV_CONTOUR_WAVES),
            v("Contour Cells", SHAPE_OV_CONTOUR_CELLS),
            v("Contour Hex", SHAPE_OV_CONTOUR_HEX),
            v("Contour Bricks", SHAPE_OV_CONTOUR_BRICKS),
            v("Contour Crosshatch", SHAPE_OV_CONTOUR_CROSSHATCH),
        ),
        // 2. Bevel & Rim Materials (15)
        family(
            SHAPE_OV_BEVEL_GLOSS,
            v("Bevel Satin", SHAPE_OV_BEVEL_SATIN),
            v("Bevel Candy", SHAPE_OV_BEVEL_CANDY),
            v("Bevel Chrome", SHAPE_OV_BEVEL_CHROME),
            v("Bevel Neon", SHAPE_OV_BEVEL_NEON),
            v("Rim Frost", SHAPE_OV_RIM_FROST),
            v("Rim Moss", SHAPE_OV_RIM_MOSS),
            v("Rim Rust", SHAPE_OV_RIM_RUST),
            v("Rim Gold Leaf", SHAPE_OV_RIM_GOLD_LEAF),
            v("Rim Charred", SHAPE_OV_RIM_CHARRED),
            v("Rim Slime", SHAPE_OV_RIM_SLIME),
            v("Rim Lava", SHAPE_OV_RIM_LAVA),
            v("Rim Electric", SHAPE_OV_RIM_ELECTRIC),
            v("Rim Glitter", SHAPE_OV_RIM_GLITTER),
            v("Rim Velvet", SHAPE_OV_RIM_VELVET),
        ),
        // 3. Core Glows & Heatmaps (5)
        family(
            SHAPE_OV_CORE_GLOW,
            v("Core Pulse", SHAPE_OV_CORE_PULSE),
            v("Core Heartbeat", SHAPE_OV_CORE_HEARTBEAT),
            v("Core Heatmap", SHAPE_OV_CORE_HEATMAP),
            v("Core X-Ray", SHAPE_OV_CORE_XRAY),
        ),
        // 4. Normal-Based Shading (10)
        family(
            SHAPE_OV_NORMAL_TOON,
            v("Normal Iridescent", SHAPE_OV_NORMAL_IRIDESCENT),
            v("Normal Pearl", SHAPE_OV_NORMAL_PEARL),
            v("Normal Holo", SHAPE_OV_NORMAL_HOLO),
            v("Normal Oil", SHAPE_OV_NORMAL_OIL),
            v("Normal Velvet", SHAPE_OV_NORMAL_VELVET),
            v("Normal Metal", SHAPE_OV_NORMAL_METAL),
            v("Normal Clay", SHAPE_OV_NORMAL_CLAY),
            v("Normal Wax", SHAPE_OV_NORMAL_WAX),
            v("Normal Glass", SHAPE_OV_NORMAL_GLASS),
        ),
        // 5. Scans, Flows, Halftone & Tech (10)
        family(
            SHAPE_OV_SCAN_CONTOUR,
            v("Scan Radial", SHAPE_OV_SCAN_RADIAL),
            v("Flow Contour", SHAPE_OV_FLOW_CONTOUR),
            v("Flow Spiral", SHAPE_OV_FLOW_SPIRAL),
            v("Flow Drip", SHAPE_OV_FLOW_DRIP),
            v("Halftone Shape", SHAPE_OV_HALFTONE_SHAPE),
            v("Stipple Shape", SHAPE_OV_STIPPLE_SHAPE),
            v("Topo Map", SHAPE_OV_TOPO_MAP),
            v("Sonar Shape", SHAPE_OV_SONAR_SHAPE),
            v("Circuit Shape", SHAPE_OV_CIRCUIT_SHAPE),
        ),
    )

    // All 40 SHAKE_* effects share the exact same 2D-pose warp shader (ShakeMoreFx.kt)
    val shakeAll = EffectType.entries.filter { it.name.startsWith("SHAKE_") }
    val shakeFamilies = listOf(
        family(shakeAll.first(), *shakeAll.drop(1).map { v(niceName(it, "SHAKE_"), it) }.toTypedArray()),
    )

    bgFamilies + lensFamilies + shapeOvFamilies + shakeFamilies
}
