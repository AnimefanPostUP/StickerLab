package com.subspace.stickerlab.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Questions and answers about the editor, shown in the help panel of the home screen. */
private val FAQ = listOf(
    "How does the Layers list work?" to
        "Top = in front. Tap a row to select it (the other tabs edit it), the eye shows / hides it, " +
        "the arrows move it one step in the drawing order. \"New\" adds a sticker, particles, a folder, " +
        "an empty or an FX Bundle; new elements go into the selected folder / empty.",
    "How do I move elements in the hierarchy?" to
        "Long-press a row and drag it. Drop it on the upper or lower edge of another row to put it " +
        "in front of / behind that row (same parent), or on the middle of a row to put it inside. " +
        "Elements keep their place on screen when they change their parent. ⋮ › Detach puts one back on the top level.",
    "What happens to elements inside another one?" to
        "Like children in Unity: they live in its coordinate system and follow its position, rotation and scale " +
        "(Transform tab › Parent › \"Follows its\" switches each off), and fade with it. Whether the parent's " +
        "motion moves them too is set in the parent's Motion tab › Target: \"Itself and its children\" (the default), " +
        "\"Only itself\" or \"Another element\".",
    "Which kinds of motion are there?" to
        "Standard: bounce, wobble, spin and the other ready-made motions; they combine. Linear Path: a list of " +
        "points (position, rotation, scale) with a falloff into and out of each point and a time per way. " +
        "Recorded: tap Record and drag on the preview, the element follows your finger. Paths and recordings " +
        "play as Loop, Ping-pong or Repeat, any number of cycles per GIF loop.",
    "What is the Z offset?" to
        "Where a child is drawn relative to its parent: negative = behind the parent, positive = in front, " +
        "larger numbers further out (-2 is behind -1). It is never 0. Children with the same Z keep their list order. " +
        "Set it in the Transform tab; dropping next to a row takes over that row's Z.",
    "Folder, Empty or FX Bundle?" to
        "Folders only organize: hide, fade or fold their content together; it keeps its own coordinate system. " +
        "Empties are invisible placeholders that carry position, rotation, scale and motion for their content. " +
        "FX Bundles carry effects and motion for their parent, their content or the siblings below them.",
    "How do I place, turn or size an element?" to
        "Transform tab: Move, Rotate or Scale, then drag on the preview. X, Y, Scale and Rotation are " +
        "sliders there too. Size and opacity are in the Sticker tab.",
    "What is the element's own anchor?" to
        "Its pivot (Transform tab › Anchor): the element turns and scales about it, and every motion or effect " +
        "whose point is \"Default\" uses it instead of its own point (e.g. wobble turns about it, not the bottom). " +
        "Place it on the preview or pick Center / Bottom / Top / Left / Right; moving it does not move the element.",
    "How do I rename an element?" to
        "Layers › ⋮ › Rename, or the name field in the Sticker tab.",
    "How does Bend / Jiggle work?" to
        "FX › Add › Bend / Jiggle opens the bone tool. Drag a joint out of the Joint box onto the sticker: " +
        "each new joint is joined to the selected one by a bone and becomes the selection, so you can draw a chain. " +
        "Move drags joints, Cut swipes bones apart, drag a joint onto the trash (or tap it) to delete it. " +
        "The Brush paints bones Stiff / Wobbly (thick vs. thin, dotted lines) or Springy / Calm (wavier vs. " +
        "straighter). The sticker flops along with its motion or its parent's motion, and the GIF still loops seamlessly. " +
        "\"Edit bones\" on the effect card reopens the tool.",
    "Where are backdrops?" to
        "Prefabs › Backdrops has ready-made patterns: tap one to fill the frame behind everything. " +
        "Tune it in FX › Scene backdrop, and save your own with Save as prefab › Backdrop.",
    "Can I see an effect before adding it?" to
        "Yes: the Add effect menu plays a live preview of every effect on the selected sticker.",
)

/** The FAQ as foldable questions. */
@Composable
fun FaqList() {
    FAQ.forEachIndexed { i, (q, a) ->
        var open by remember { mutableStateOf(i == 0) }
        Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 6.dp, horizontal = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(q, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, Modifier.size(20.dp))
            }
            if (open) Text(
                a, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (i < FAQ.lastIndex) HorizontalDivider()
    }
}
