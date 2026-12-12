package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The "Settings layout" app setting: true = the settings of an effect / motion card are bundled
 * behind one row of category buttons and the picked bundle shows in a container ([SettingBundles]);
 * false = every group is its own foldout box ([SectionBox]), all below each other.
 */
val LocalBundleTabs = compositionLocalOf { true }

/** One group of settings of a [SettingBundle]: a [SectionBox] in the foldout layout. */
class SettingPart(
    val key: String,
    val title: String,
    val count: Int = 0,
    val content: @Composable ColumnScope.() -> Unit,
)

/** Several [parts] shown together behind one category button ([label]). */
class SettingBundle(val label: String, val parts: List<SettingPart>)

/**
 * The settings of a card in [bundles] (empty ones are left out). Container layout: one row of
 * category buttons, the picked bundle (remembered under [navKey]) in a box below, its parts with
 * small titles when there are several. Foldout layout: every part as its own [SectionBox].
 */
@Composable
fun SettingBundles(navKey: String, bundles: List<SettingBundle>) {
    val shown = bundles.filter { it.parts.isNotEmpty() }
    if (shown.isEmpty()) return
    if (!LocalBundleTabs.current) {
        shown.forEach { b -> b.parts.forEach { p -> SectionBox(p.key, p.title, p.count, content = p.content) } }
        return
    }
    Folds.Init()
    val i = Folds.openIndex(navKey).coerceIn(0, shown.size - 1)
    if (shown.size > 1) {
        SegmentedBar(shown.map { it.label }, i, Modifier.fillMaxWidth().padding(top = 2.dp)) { Folds.setIndex(navKey, it) }
    }
    val parts = shown[i].parts
    val shape = RoundedCornerShape(8.dp)
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), shape)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        parts.forEachIndexed { n, p ->
            if (parts.size > 1) {
                Text(
                    p.title.uppercase(), fontSize = 9.5.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 2.dp, top = if (n > 0) 6.dp else 0.dp, bottom = 2.dp),
                )
            }
            PackedColumn(Modifier.fillMaxWidth(), content = p.content)
        }
    }
}
