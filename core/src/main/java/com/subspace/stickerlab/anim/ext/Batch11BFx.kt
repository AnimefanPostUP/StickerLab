package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch11BFx() {
    fx(
        ModType.WATER_BALLOON_BURST, "Water balloon burst", ModGroup.OVERLAY,
        "Droplets spraying with a splash.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FEATHER_FIGHT, "Feather pillow fight", ModGroup.OVERLAY,
        "Feathers puffing and floating in the air.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SOAP_FOAM, "Soap foam float", ModGroup.OVERLAY,
        "White foam clumps rising and popping.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DRAGONFLIES, "Dragonfly flight", ModGroup.OVERLAY,
        "Iridescent insects darting in loops.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MOTH_SWARM, "Moth swarm light", ModGroup.OVERLAY,
        "Moths circling a bright point.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BAT_COLONY, "Bat colony exit", ModGroup.OVERLAY,
        "Dark bats streaming across the sky.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MURMURATION, "Starling murmuration", ModGroup.OVERLAY,
        "A flock shaping flowing waves.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FILM_DUST_PASS, "Film dust pass", ModGroup.OVERLAY,
        "Little white hairs and specks flick across.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DIRTY_WINDSHIELD, "Dirty windshield", ModGroup.OVERLAY,
        "Grime streaks that a wiper clears and refills.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STEAM_MIRROR, "Steamed bathroom mirror", ModGroup.OVERLAY,
        "A fogged surface with a finger-wiped streak.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.RAIN_ON_CAMERA, "Rain on camera", ModGroup.OVERLAY,
        "Running droplets distorting the view.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CRACKED_SCREEN, "Cracked screen overlay", ModGroup.OVERLAY,
        "Spider cracks spreading from an impact.",
        listOf(amount()), recolor { null },
    )
}
