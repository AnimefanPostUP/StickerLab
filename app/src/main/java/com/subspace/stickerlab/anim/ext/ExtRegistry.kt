package com.subspace.stickerlab.anim

/**
 * The one list of drop-in effects (docs/adding-effects.md). Each file in this folder defines one
 * `internal fun GenReg.xxxFx()` that registers its effects with `fx(...)`; add its call here.
 */
internal fun GenReg.extFx() {
    color1Fx()
    color2Fx()
    color3Fx()
    filter3Fx()
    distort2Fx()
    distort3Fx()
    trans2Fx()
    distort4Fx()
    camera1Fx()
    reaction1Fx()
    mixed1Fx()
    filter1Fx()
    filter2Fx()
    stylize1Fx()
    material1Fx()
    light1Fx()
    distort1Fx()
    trans1Fx()
    overlay1Fx()
    // myNewFx()   <- one line per file in this folder
}
