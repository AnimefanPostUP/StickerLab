package com.subspace.stickerlab.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The GPU fast paths are on unless switched off since they became the default. */
class FastDefaultsTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun onForNewAndOldInstalls() {
        for (saved in listOf("{}", """{"fastGpu":false,"fastApproximate":false}""")) {
            val s = json.decodeFromString<AppSettings>(saved)
            assertTrue(s.fastGpu)
            assertTrue(s.fastApproximate)
        }
    }

    @Test fun switchedOffStaysOff() {
        val off = json.encodeToString(AppSettings(fastGpu = false, fastApproximate = false))
        val s = json.decodeFromString<AppSettings>(off)
        assertFalse(s.fastGpu)
        assertFalse(s.fastApproximate)
    }
}
