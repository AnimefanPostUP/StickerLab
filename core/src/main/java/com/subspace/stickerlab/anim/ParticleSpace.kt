package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import kotlin.math.roundToInt

/**
 * What born particles move with ("Particle space"; the key is that of the old switch "Leave behind"): the system ("Local"), nothing
 * ("Global": they stay in the scene) or an anchor of the scene ([Element.particleSpaceAnchor]), which carries, turns and scales them.
 */
object ParticleSpace {
    const val KEY = "leaveBehind"

    /** They do not move with the system: each goes by where that was at its birth. */
    fun leaves(el: Element) = el.particle(KEY) > 0.5f

    /** The anchor that carries them; null = none (one that is gone carries nothing: as Global). */
    fun anchor(ev: SceneEval, el: Element): String? =
        el.particleSpaceAnchor.takeIf { el.particle(KEY).roundToInt() == ParticleSpecs.SPACE_ANCHOR && ev.doc.anchor(it) != null }

    /** Where a particle born at [then] has its system now ([ev]), when an anchor carries it: as felt, like [ElementState.felt]. Null = no anchor does. */
    fun carried(ev: SceneEval, then: SceneEval, st: ElementState): Matrix? {
        val id = anchor(ev, st.el) ?: return null
        return Matrix(then.state(st.el.id)?.world ?: st.world).apply {
            postConcat(MatrixMath.inverse(then.anchorSpace(id))); postConcat(ev.anchorSpace(id))
            // (in a Fake motion container what is felt is brought to where it is drawn)
            if (st.felt !== st.world) { postConcat(MatrixMath.inverse(st.world)); postConcat(st.felt) }
        }
    }
}
