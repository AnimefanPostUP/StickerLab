package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.BgStyles
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesTest {
    @Test fun everyBackgroundHasItsOwnKey() {
        assertEquals(BgStyles.size, BgStyles.styles.indices.map { Favorites.bg(it) }.toSet().size)
    }

    @Test fun toggledOnAndOff() {
        val key = Favorites.fx(EffectType.GRADIENT)
        val on = AppSettings().toggleFavorite(key)
        assertTrue(key in on.favorites)
        assertFalse(key in on.toggleFavorite(key).favorites)
    }

    @Test fun favoritesAreInTheBackup() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val s = AppSettings(favorites = setOf(Favorites.motion("pulse"), Favorites.bg(0)), favoritesFirst = true)
        val back = json.decodeFromString(LabBackup.Backup.serializer(), json.encodeToString(LabBackup.Backup.serializer(), LabBackup.Backup(settings = s)))
        assertEquals(s.favorites, back.settings?.favorites)
        assertEquals(true, back.settings?.favoritesFirst)
    }

    @Test fun liftedItemsLeaveTheirGroups() {
        val groups = listOf("a" to listOf(1, 2), "b" to listOf(3))
        assertEquals(groups, Favorites.without(groups, emptyList()))
        assertEquals(listOf("a" to listOf(1)), Favorites.without(groups, listOf(2, 3)))
    }
}
