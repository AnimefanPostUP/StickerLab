package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal fun GenReg.laserLine1Fx() {
    val B = EffectGroup.BACKGROUND
    fun laserFx(
        type: EffectType,
        label: String,
        about: String,
        c1: Long = 0xFF00FFCC,
        c2: Long = 0xFFFF00AA,
        fn: Gx.(c: Canvas, p: Paint, k: Float, sc: Float, ph: Float, c1: Int, c2: Int) -> Unit,
    ) = fx(
        type, label, B, about,
        listOf(amount("Opacity", 0.85f), size("Density", 0.5f), speed("Speed / loop", -4, 4, 1), lineW(), ang("angle", "Angle", 0f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val sc = 0.35f + p("size") * 1.3f
            val ph = sp * t * TAU
            c.save()
            c.rotate(p("angle"), frame.centerX(), frame.centerY())
            fn(c, p, amt, sc, ph, withA(col("color"), (amt * 255).toInt()), withA(col("color2"), (amt * 255).toInt()))
            c.restore()
            true
        },
        colors = listOf(col("color", "Laser 1", c1), col("color2", "Laser 2", c2)),
        clip = false,
    )

    val types = listOf(
        EffectType.LASER_LINE_1, EffectType.LASER_LINE_2, EffectType.LASER_LINE_3, EffectType.LASER_LINE_4, EffectType.LASER_LINE_5,
        EffectType.LASER_LINE_6, EffectType.LASER_LINE_7, EffectType.LASER_LINE_8, EffectType.LASER_LINE_9, EffectType.LASER_LINE_10,
        EffectType.LASER_LINE_11, EffectType.LASER_LINE_12, EffectType.LASER_LINE_13, EffectType.LASER_LINE_14, EffectType.LASER_LINE_15,
        EffectType.LASER_LINE_16, EffectType.LASER_LINE_17, EffectType.LASER_LINE_18, EffectType.LASER_LINE_19, EffectType.LASER_LINE_20,
        EffectType.LASER_LINE_21, EffectType.LASER_LINE_22, EffectType.LASER_LINE_23, EffectType.LASER_LINE_24, EffectType.LASER_LINE_25,
        EffectType.LASER_LINE_26, EffectType.LASER_LINE_27, EffectType.LASER_LINE_28, EffectType.LASER_LINE_29, EffectType.LASER_LINE_30,
        EffectType.LASER_LINE_31, EffectType.LASER_LINE_32, EffectType.LASER_LINE_33, EffectType.LASER_LINE_34, EffectType.LASER_LINE_35,
        EffectType.LASER_LINE_36, EffectType.LASER_LINE_37, EffectType.LASER_LINE_38, EffectType.LASER_LINE_39, EffectType.LASER_LINE_40,
        EffectType.LASER_LINE_41, EffectType.LASER_LINE_42, EffectType.LASER_LINE_43, EffectType.LASER_LINE_44, EffectType.LASER_LINE_45,
        EffectType.LASER_LINE_46, EffectType.LASER_LINE_47, EffectType.LASER_LINE_48, EffectType.LASER_LINE_49, EffectType.LASER_LINE_50,
        EffectType.LASER_LINE_51, EffectType.LASER_LINE_52, EffectType.LASER_LINE_53, EffectType.LASER_LINE_54, EffectType.LASER_LINE_55,
        EffectType.LASER_LINE_56, EffectType.LASER_LINE_57, EffectType.LASER_LINE_58, EffectType.LASER_LINE_59, EffectType.LASER_LINE_60,
        EffectType.LASER_LINE_61, EffectType.LASER_LINE_62, EffectType.LASER_LINE_63, EffectType.LASER_LINE_64, EffectType.LASER_LINE_65,
        EffectType.LASER_LINE_66, EffectType.LASER_LINE_67, EffectType.LASER_LINE_68, EffectType.LASER_LINE_69, EffectType.LASER_LINE_70,
        EffectType.LASER_LINE_71, EffectType.LASER_LINE_72, EffectType.LASER_LINE_73, EffectType.LASER_LINE_74, EffectType.LASER_LINE_75,
        EffectType.LASER_LINE_76, EffectType.LASER_LINE_77, EffectType.LASER_LINE_78, EffectType.LASER_LINE_79, EffectType.LASER_LINE_80,
        EffectType.LASER_LINE_81, EffectType.LASER_LINE_82, EffectType.LASER_LINE_83, EffectType.LASER_LINE_84, EffectType.LASER_LINE_85,
        EffectType.LASER_LINE_86, EffectType.LASER_LINE_87, EffectType.LASER_LINE_88, EffectType.LASER_LINE_89, EffectType.LASER_LINE_90,
        EffectType.LASER_LINE_91, EffectType.LASER_LINE_92, EffectType.LASER_LINE_93, EffectType.LASER_LINE_94, EffectType.LASER_LINE_95,
        EffectType.LASER_LINE_96, EffectType.LASER_LINE_97, EffectType.LASER_LINE_98, EffectType.LASER_LINE_99, EffectType.LASER_LINE_100,
    )

    // 1-25: Sweeping Concert Laser Beams
    for (idx in 0 until 25) {
        val beams = 4 + (idx % 7) * 2
        val originY = if (idx % 2 == 0) -0.55f else 0.55f
        val spread = 0.6f + (idx % 5) * 0.25f
        laserFx(types[idx], "Laser Fan ${idx + 1}", "Sweeping concert laser fan beams.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val ox = fr0.centerX() + sin(ph) * fr0.width() * 0.2f * (idx % 3)
            val oy = fr0.centerY() + originY * fr0.height()
            val lw = max(1f, u * 0.003f)
            val n = max(2, (beams * sc).toInt())
            for (i in 0 until n) {
                val a = -PI.toFloat() * 0.5f + ((i / max(1, n - 1).toFloat()) - 0.5f) * spread + sin(ph + i * 0.3f) * 0.35f
                stroke(p, if (i % 2 == 0) c1 else c2, lw)
                val len = u * 1.6f
                c.drawLine(ox, oy, ox + cos(a) * len, oy + (if (originY < 0) 1f else -1f) * abs(sin(a)) * len, p)
            }
        }
    }

    // 26-50: Crossed Laser Grids & Perspective Floors
    for (idx in 25 until 50) {
        val v = idx - 25
        val lines = 8 + (v % 6) * 3
        laserFx(types[idx], "Laser Grid ${v + 1}", "Thin-line perspective laser grid.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.0025f)
            val n = max(4, (lines * sc).toInt())
            val hy = fr0.centerY() + (v % 3 - 1) * fr0.height() * 0.12f
            stroke(p, c1, lw)
            for (i in -n..n) {
                val xTop = fr0.centerX() + i * (fr0.width() / n) * 0.35f
                val xBot = fr0.centerX() + i * (fr0.width() / n) * 1.4f
                c.drawLine(xTop, hy, xBot, fr0.bottom, p)
            }
            stroke(p, c2, lw)
            val shift = (ph / TAU) % 1f
            for (i in 0 until n) {
                val q = ((i + shift) / n)
                val y = hy + q * q * (fr0.bottom - hy)
                c.drawLine(fr0.left, y, fr0.right, y, p)
            }
        }
    }

    // 51-75: Radial Laser Starbursts
    for (idx in 50 until 75) {
        val v = idx - 50
        val rays = 12 + (v % 8) * 4
        laserFx(types[idx], "Laser Burst ${v + 1}", "Spinning thin-line laser starburst.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.0022f)
            val n = max(6, (rays * sc).toInt())
            val len = u * 1.2f
            for (i in 0 until n) {
                val a = i * TAU / n + ph * (if (v % 2 == 0) 1f else -1f)
                val r0 = u * (0.05f + 0.08f * sin(ph * 2f + i))
                stroke(p, if (i % 2 == 0) c1 else c2, lw)
                c.drawLine(fr0.centerX() + cos(a) * r0, fr0.centerY() + sin(a) * r0, fr0.centerX() + cos(a) * len, fr0.centerY() + sin(a) * len, p)
            }
        }
    }

    // 76-100: Laser Tunnel Frames
    for (idx in 75 until 100) {
        val v = idx - 75
        val rings = 8 + (v % 5) * 2
        laserFx(types[idx], "Laser Tunnel ${v + 1}", "Zooming thin-line laser tunnel.") { c, p, _, sc, ph, c1, c2 ->
            val fr0 = frame
            val lw = max(1f, u * 0.0025f)
            val n = max(4, (rings * sc).toInt())
            val shift = ((ph / TAU) % 1f + 1f) % 1f
            for (i in 0 until n) {
                val q = ((i + shift) / n)
                val w = fr0.width() * 0.55f * q * q
                val h = fr0.height() * 0.55f * q * q
                stroke(p, if (i % 2 == 0) c1 else c2, lw)
                c.drawRect(fr0.centerX() - w, fr0.centerY() - h, fr0.centerX() + w, fr0.centerY() + h, p)
            }
        }
    }
}
