package com.subspace.stickerlab.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectSearchTest {
    @Test fun everyWordIsInTheTitleOrTheFolder() {
        assertTrue(found("", "Anything", null))
        assertTrue(found("  ", ""))
        assertTrue(found("foo", "Food", null))
        assertTrue(found("FOOD snail", "Snail food", null))
        assertTrue(found("cat food", "Cat", "Food"))
        assertFalse(found("cat food", "Cat", null))
        assertFalse(found("dog", "", "Cats"))
    }
}
