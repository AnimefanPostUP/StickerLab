package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test

/** The landscape layout's panel width: as set, within its limits, the preview always keeping some room. */
class SidePanelWidthTest {
    @Test fun keepsWhatFits() = assertEquals(400, AppSettings.sidePanelWidth(400, 891))
    @Test fun notNarrowerThanTheLeast() = assertEquals(AppSettings.MIN_SIDE_PANEL_WIDTH, AppSettings.sidePanelWidth(50, 891))
    @Test fun leavesRoomForThePreview() = assertEquals(700, AppSettings.sidePanelWidth(5000, 1000))
    @Test fun narrowWindowGoesBelowTheLeast() = assertEquals(280, AppSettings.sidePanelWidth(400, 400))
    @Test fun settingsHeightStaysOnTheScreen() = assertEquals(
        listOf(null, AppSettings.MIN_PANEL_HEIGHT, 300, 380), listOf(0, 20, 300, 900).map { AppSettings.settingsHeight(it, 380) },
    )
}
