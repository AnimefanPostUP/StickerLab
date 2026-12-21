package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/**
 * An imported Shadertoy-style shader ([ModType.SHADER_FX], see docs/shader-import.md): its GLSL as
 * pasted (translated to AGSL when used, so a better translator helps old projects too) and the
 * constants (`#define X 1.0`, `const float X = 1.0;`) the user chose to expose as settings.
 * Settings declared as annotated `uniform`s need nothing here: they come from the source.
 */
@Serializable
data class ShaderDef(
    val id: String,
    val name: String,
    val glsl: String,
    val exposed: List<String> = emptyList(),
    /** [glsl] is HLSL (a pixel shader, optionally with a vertex shader), converted first ([com.subspace.stickerlab.anim.HlslTranslator]). */
    val hlsl: Boolean = false,
)

/** One number a shader exposes (a slider, a whole number, a choice or a switch). */
data class ShaderParam(
    /** The setting's key in [VisualMod.params]. */
    val key: String,
    /** The uniform it feeds in the AGSL source (for a [kind] BOOL the float one). */
    val uniform: String,
    val label: String,
    val min: Float,
    val max: Float,
    val def: Float,
    val kind: ParamKind = ParamKind.FLOAT,
    val options: List<String> = emptyList(),
    /** Which component of a vector uniform (0, 1) or -1 for a plain one. */
    val comp: Int = -1,
    /** Components of the vector uniform it belongs to (1 = plain). */
    val width: Int = 1,
)

/** A color a shader exposes (a `vec3` / `vec4` uniform). */
data class ShaderColor(val key: String, val uniform: String, val label: String, val def: Int, val alpha: Boolean)
