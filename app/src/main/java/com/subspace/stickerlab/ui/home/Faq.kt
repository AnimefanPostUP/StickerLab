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
    "What is the little purple hat on some buttons?" to
        "It marks buttons that do something else when you hold them: a menu with more choices, trying an effect " +
            "before adding it, dragging, folding up menus… In a list of alike things (tiles, rows, tabs) only the first " +
            "one has it, but holding works on all of them. Settings › Hold hints shows a dot, square or triangle " +
            "instead, or turns it off once you know them.",
    "How do I sort animations into folders?" to
        "Create a folder with the folder button next to Folders / All. Long-press an animation for its menu " +
            "(Move to folder, Select…), or long-press and drag it onto another animation (makes a folder of both), onto a folder tile or onto a folder in the bar that " +
            "appears at the top. The checklist button selects several at once. Long-press a folder to rename or remove " +
            "it (what is in it moves to where the folder was) or to give it a picture and a color (Icon & color). " +
            "Folders can hold folders: drag one onto another, or add one while a folder is open. " +
            "Images imported while a folder is open go into it; \"All\" lists every animation.",
    "How do I back up a project or send it to someone?" to
        "Long-press an animation › Share project file (to a messenger, mail, Drive…) or Save project file…. A project " +
            "file (.stickerlab.zip) holds everything: pictures, animation, title and the fonts its texts use. The " +
            "import / export button at the top saves many at once (all, a folder or the selection) into a folder you pick, " +
            "as project files or as finished GIFs. Import project files… opens them again as new animations (in the open " +
            "folder); a project file opened or shared from another app is imported the same way.",
    "How does the Layers list work?" to
        "Top = in front. Tap a row to select it (the other tabs edit it), the eye shows / hides it, " +
        "the arrows move it one step in the drawing order. \"New\" adds an image, particles, a folder, " +
        "an empty or an FX Bundle; new elements go into the selected folder / empty.",
    "How do I move elements in the hierarchy?" to
        "Drag a row by its ⠿ handle (or long-press the row and drag). Drop it on the upper or lower edge of another row to put it " +
        "in front of / behind that row (same parent), or on the middle of a row to put it inside. " +
        "Elements keep their place on screen when they change their parent. ⋮ › Detach puts one back on the top level.",
    "What happens to elements inside another one?" to
        "Like children in Unity: they live in its coordinate system and follow its position, rotation and scale " +
        "(Element tab › Parent › \"Follows its\" switches each off), and fade with it. Whether the parent's " +
        "motion moves them too is set in the parent's Motion tab › Target: \"Self + Children\" (the default), " +
        "\"Self\" or \"Target\" (another element). With Self + Children, \"Children get its\" Move / Rotate / Scale picks " +
        "which parts of the motion are passed on; a child's own Motion tab › \"Takes from\" picks which parts it accepts.",
    "Which kinds of motion are there?" to
        "Motions are components, like effects: Motion tab › Add motion shows a live preview of each. Standard: bounce, " +
        "wobble, spin and the other ready-made motions. Linear Path: a list of points (position, rotation, scale) with a " +
        "falloff into and out of each point and a time per way. Recorded: tap Record and drag on the preview, the element " +
        "follows your finger. All of them work together, applied from the top of the list down (arrows change the order). " +
        "Each is Additive (on top of the motions above it) or Overwrite (replaces them): tap the label on its card. " +
        "Paths and recordings play as Loop, Ping-pong or Repeat, any number of cycles per GIF loop.",
    "How do I change a motion's timing?" to
        "Every motion has a Speed curve row (Motion tab). Tap it: drag joints from the Joint box onto the graph " +
            "(time → right, progress ↑); they connect in order of time. Steeper = faster, flat = pause; the duration stays " +
            "the same, so the loop stays seamless. Drop a joint on the trash to delete it, or pick a preset like " +
            "\"Fast start, slow end\". \"Each cycle\" shapes every bounce / turn, \"Whole loop\" the loop once. " +
            "Animated effects (strobe, hue cycle, glitch, rain, blur pulses…) have a Speed curve row on their card too. " +
            "In the curve editor, Copy and Paste carry a curve over to any other motion or effect; copying a whole " +
            "effect or motion (⋮ on its card) takes its speed curve along.",
    "Can effects go diagonal?" to
        "Blur, Wave, Scanlines and Speed lines have a \"Free\" direction with a Rotation value. The button next to " +
            "any angle opens the Rotation panel: drag around the dial (0° = right, clockwise), snap in 1° / 5° / 15° / " +
            "45° steps, nudge by ±5 / ±20, turn by 90° or reset.",
    "What is the Z offset?" to
        "Where a child is drawn relative to its parent: negative = behind the parent, positive = in front, " +
        "larger numbers further out (-2 is behind -1). It is never 0. Children with the same Z keep their list order. " +
        "Set it in Element › Parent; dropping next to a row takes over that row's Z.",
    "Folder, Empty or FX Bundle?" to
        "Folders only organize: hide, fade or fold their content together; it keeps its own coordinate system. " +
        "Empties are invisible placeholders that carry position, rotation, scale and motion for their content. " +
        "FX Bundles carry effects and motion for their parent, their content or the siblings below them.",
    "How do I place, turn or size an element?" to
        "Pause and select it: drag its box to move it, the round handle over the box to turn it, a corner " +
        "to scale it evenly, a side to stretch it. The other tools are at the preview's top left (or in the top bar's menu while folded): " +
        "Free (drag to move, pinch with two fingers to scale and turn), Move, Rotate or Scale. X, Y, Scale and Rotation " +
        "are sliders in Element tab › Transform too. Size, opacity, blend mode and the picture are in the foldout below it.",
    "What is the element's own anchor?" to
        "Its pivot (Element tab › Anchor): the element turns and scales about it, and every motion or effect " +
        "whose point is \"Default\" uses it instead of its own point (e.g. wobble turns about it, not the bottom). " +
        "Place it on the preview or pick Center / Bottom / Top / Left / Right; moving it does not move the element.",
    "How do I rename an element?" to
        "Layers › ⋮ › Rename, or the name field in Element › Image.",
    "How do Bones work?" to
        "Motion › Add motion › Bones opens the Bone Editor: the element alone (the scene and its children optional, " +
        "burger menu), still in its rest pose while locked. Tap empty room (or drag the green + out) for a joint: it is joined " +
        "to the selected one by a bone. Drag joints to move them, onto the red − to delete them. Connect › Cut cuts the bones you draw a line across, " +
        "Connect joins two joints. The Brush paints Stiffness, Springiness, Stretch (green), Squish (red) (and Limit) up (+) or down (−) " +
        "or toward a value (Set); hold a value's button to paint several at once. Wires edits one bone with the upright sliders. Weight paints how much each bone carries each spot " +
        "(switch painted weights on first): Add, Set, Blur and Smear; weakening one bone strengthens its neighbors. " +
        "Unlock the bones and drag the handle at the bottom right to shake it live; the split view plays it with a test " +
        "motion. The Bones tab holds the general settings and the list of bones (names, shown on the preview when " +
        "selected). The tree button in the bone list shows a bone in Layers: drop an element onto it there to hang it on that bone.",
    "How do I add a background?" to
        "Layers › New › Panel adds one at the bottom: an animated pattern filling the frame. Its look comes from its " +
            "effects (Effects tab › Backgrounds); blend mode and opacity work on it like on any element. " +
            "Prefabs › Backgrounds has ready-made ones (they restyle the selected panel or add one). " +
            "With depth on (Layers › Depth), give panels different depths for parallax layers.",
    "Where is the color key?" to
        "It is an effect now: Effects › Add › Color key. Pick the key color with the eyedropper in its color picker. " +
            "It works on the picture itself, so it always applies first. Basic brightness / contrast / saturation / hue " +
            "are in Effects › Color.",
    "What are pins and globals?" to
        "Tap the value of any slider, color or text and switch on \"Pin\" (marked 📌); an image's picture in " +
            "Element › Image › Picture. Library › Globals lists them all, so reusing a scene means changing only those. " +
            "A global is a value of its own that many settings follow: make one there, then pick it in the panel of each pinned value. " +
            "\"Same picture as\" links an image's picture to another image's.",
    "Where are Media and Anchors?" to
        "In the Library tab, as two sub tabs. Media: every picture imported into the project, which images use " +
            "it, and the unused ones marked in red; import pictures, add one as an image, or remove unused ones. " +
            "Anchors: named points to place effects and motions on.",
    "What is the Camera?" to
        "The fixed first row in Layers: the view the GIF / video is filmed through. Its motions (Motion tab) move " +
            "the camera, not the elements, so the scene moves the other way in the picture (panels always fill " +
            "the frame). Its effects and color (Effects tab) work on the finished picture. Tap \"View\" on its row to preview " +
            "through the camera (edit marks are hidden then); exports always use it. The eye switches the camera off.",
    "Can I zoom into the preview?" to
        "Tap the lock button at the top right of the preview: pinch to zoom, drag to pan (with two fingers while " +
            "placing or editing bones). The target button fits the frame again; locking resets the view. The eye button " +
            "next to it shows / hides the bones.",
    "Can I save a video?" to
        "Yes: Save › Video (MP4). It plays the loop several times (at least 3 seconds by default; set the loops in the " +
        "dialog). Video has no transparency, so empty areas get the edge color from the Output tab. Saved to Movies/StickerLab.",
    "What do the blend modes do?" to
        "Element tab › Blend mode: every mode shows a small sample of what it does to the colors behind the element, " +
        "and the chosen one is explained below the tiles.",
    "Can particles trail behind a moving element?" to
        "Yes: particle system › Movement › \"Leave behind\". Each particle then stays where it was born instead of " +
        "moving with the system, so a moving image leaves a trail of sparks.",
    "Can I see an effect before adding it?" to
        "Yes: the Add effect menu plays a live preview of every effect on the selected image.",
)

/** The FAQ as foldable questions. */
@Composable
fun FaqList() {
    com.subspace.stickerlab.ui.common.Folds.Init()
    FAQ.forEachIndexed { i, (q, a) ->
        val key = "faq/$q"
        val open = com.subspace.stickerlab.ui.common.Folds.isOpen(key, default = i == 0)
        Column(Modifier.fillMaxWidth().clickable { com.subspace.stickerlab.ui.common.Folds.set(key, !open) }.padding(vertical = 6.dp, horizontal = 4.dp)) {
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
