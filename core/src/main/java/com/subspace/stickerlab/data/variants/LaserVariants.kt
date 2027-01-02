package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Groups the 300 laser & thin-line pattern effects into 12 base families of 25 variants each. */
internal val laserVariants: List<FxFamily> by lazy {
    val all = EffectType.entries.filter { it.name.startsWith("LASER_LINE_") }
        .associateBy { it.name.removePrefix("LASER_LINE_").toInt() }
    val groups = listOf(
        1 to "Laser Fan",
        26 to "Laser Grid",
        51 to "Laser Burst",
        76 to "Laser Tunnel",
        101 to "Thin Hatch",
        126 to "Moire Lines",
        151 to "Thin Rings",
        176 to "Wave Lines",
        201 to "Lissajous",
        226 to "Guilloche",
        251 to "Data Lines",
        276 to "Laser Radar",
    )
    groups.map { (start, label) ->
        val head = all.getValue(start)
        val vars = (1 until 25).map { offset ->
            v("$label ${offset + 1}", all.getValue(start + offset))
        }
        family(head, *vars.toTypedArray())
    }
}
