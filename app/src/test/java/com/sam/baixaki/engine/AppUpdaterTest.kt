package com.sam.baixaki.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun isVersionNewer_comparesSemanticVersionsCorrectly() {
        assertTrue(AppUpdater.isVersionNewer("1.2.1", "1.2.2"))
        assertTrue(AppUpdater.isVersionNewer("1.2.9", "1.2.10"))
        assertTrue(AppUpdater.isVersionNewer("1.2.0", "1.3.0"))
        assertFalse(AppUpdater.isVersionNewer("1.2.5", "1.2.5"))
        assertFalse(AppUpdater.isVersionNewer("1.2.5", "1.2.4"))
    }
}
