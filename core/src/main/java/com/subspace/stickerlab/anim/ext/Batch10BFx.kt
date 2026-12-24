package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch10BFx() {
    fx(
        ModType.FACE_DETECT_BOX, "Face detect box", ModGroup.CAMERA,
        "A yellow tracking square follows and snaps to the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SLOWMO_SMEAR, "Slow motion smear", ModGroup.CAMERA,
        "Motion trails with smooth ease.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BULLET_FREEZE, "Bullet freeze", ModGroup.CAMERA,
        "Everything stops while a ripple travels through.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.REVERSE_ECHO, "Reverse echo", ModGroup.CAMERA,
        "A ghost that plays backward behind the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DIOPTER_BLUR, "Split diopter blur", ModGroup.CAMERA,
        "A soft diagonal boundary with sharp and blurred sides.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SHOCK_JAW_DROP, "Shocked jaw drop", ModGroup.REACTION,
        "The element stretches downward as lines shake out.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BLUSH_STEAM, "Blushing steam", ModGroup.REACTION,
        "Pink cheeks and little steam puffs rising.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.RAGE_VEINS, "Rage veins", ModGroup.REACTION,
        "Red tint, throbbing marks and puff clouds.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.JOY_TEARS, "Tears of joy spray", ModGroup.REACTION,
        "Streams of tears shooting sideways.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SWEAT_FLOOD, "Nervous sweat flood", ModGroup.REACTION,
        "Many drops sliding down with a shake.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HEARTBREAK_CRACK, "Heartbroken crack", ModGroup.REACTION,
        "A crack runs through a heart over the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LOVESTRUCK_BOUNCE, "Lovestruck bounce", ModGroup.REACTION,
        "Hearts rise as the element bounces.",
        listOf(amount()), recolor { null },
    )
}
