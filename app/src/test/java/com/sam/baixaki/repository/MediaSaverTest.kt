package com.sam.baixaki.repository

import com.sam.baixaki.engine.MediaSaver
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaSaverTest {

    @Test
    fun sanitizeFileName_replacesForbiddenCharacters() {
        assertEquals("arquivo___txt", MediaSaver.sanitizeFileName("arquivo<>:txt"))
    }

    @Test
    fun sanitizeFileName_blankReturnsDefault() {
        assertEquals("arquivo", MediaSaver.sanitizeFileName(""))
        assertEquals("arquivo", MediaSaver.sanitizeFileName("   "))
    }

    @Test
    fun sanitizeFileName_trimsDots() {
        assertEquals("arquivo", MediaSaver.sanitizeFileName("...arquivo..."))
    }

    @Test
    fun sanitizeFileName_respectsMaxLength() {
        val long = "a".repeat(200)
        assertEquals(95, MediaSaver.sanitizeFileName(long, 95).length)
    }

    @Test
    fun guessMimeType_returnsCorrectMime() {
        assertEquals("audio/mpeg", MediaSaver.guessMimeType("musica.mp3"))
        assertEquals("video/mp4", MediaSaver.guessMimeType("video.mp4"))
        assertEquals("application/zip", MediaSaver.guessMimeType("pacote.zip"))
        assertEquals("application/octet-stream", MediaSaver.guessMimeType("desconhecido.xyz"))
    }
}
