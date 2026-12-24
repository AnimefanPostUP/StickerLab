package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch12BFx() {
    fx(
        ModType.STREETLIGHT_MOTHS, "Streetlight moths", ModGroup.OVERLAY,
        "Cone of lamp light with bugs flying in it.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.COBWEB_CORNERS, "Cobweb corners", ModGroup.OVERLAY,
        "Webs hanging with a tiny spider swaying.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.IVY_FRAME, "Ivy frame growth", ModGroup.OVERLAY,
        "Ivy slowly grows around the frame edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.ROPE_TASSELS, "Rope swing tassels", ModGroup.OVERLAY,
        "Hanging tassels swinging along the top.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CURTAIN_SIDES, "Curtain sway sides", ModGroup.OVERLAY,
        "Velvet drapes at the sides gently moving.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.STAGE_SMOKE_FLOOR, "Stage smoke floor", ModGroup.OVERLAY,
        "Low smoke crawling along the bottom.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CREDITS_BAR, "Rolling credits bar", ModGroup.OVERLAY,
        "Tiny scrolling credits lines along the side.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.BARCODE_SCAN, "Barcode scan pass", ModGroup.OVERLAY,
        "A red line scans across a barcode label.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PRICE_LABELS, "Price gun labels", ModGroup.OVERLAY,
        "Stuck-on stickers popping onto the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CHECKOUT_BEEP, "Checkout beep", ModGroup.OVERLAY,
        "Scanner flash with a \"beep\" ring.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.INVADERS_ROW, "Pixel invaders row", ModGroup.OVERLAY,
        "A row of pixel aliens stepping across the top.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PAC_CHASE, "Pac chase dots", ModGroup.OVERLAY,
        "A chomping character eats dots across the bottom.",
        listOf(amount()), recolor { null },
    )
}
