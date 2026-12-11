package com.xmltoword.docx

import java.util.Base64

/**
 * Renders the visual icon (PNG bytes) shown inside Word for an embedded attachment.
 * Android provides a Canvas-based implementation with sharp text labels; JVM tests can use [FallbackIconRenderer].
 */
fun interface IconRenderer {
    fun renderPng(displayLabel: String, extension: String): ByteArray
}

/**
 * Minimal valid 1x1 PNG fallback for headless JVM usage or tests.
 */
object FallbackIconRenderer : IconRenderer {
    private val MINIMAL_PNG: ByteArray = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="
    )

    override fun renderPng(displayLabel: String, extension: String): ByteArray = MINIMAL_PNG.copyOf()
}
