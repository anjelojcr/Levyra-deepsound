package com.luc4n3x.levyra.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseHighlightsFallbackTest {
    @Test
    fun fallsBackToMarkdownBulletsAndSkipsTechnicalVerificationLines() {
        val body = """
            ## Novedades en Levyra 3.2.10.5

            - **Ocultar botón manual**: Ahora puedes esconder el botón de rotación en Ajustes.
            - **Guardar `.lrc` offline**: Guarda letras sincronizadas junto a tus archivos locales.
            - Ver [detalles](https://example.com) en la pantalla de inicio.

            ### Verificación
            - APK firmado (`arm64-v8a`, `28.75 MB`)
            - SHA-256: `abc123`
            - Commit: `938f5aa71`
        """.trimIndent()

        val parsed = releaseNoteHighlights(body)
        assertEquals(
            listOf(
                "Ocultar botón manual: Ahora puedes esconder el botón de rotación en Ajustes.",
                "Guardar .lrc offline: Guarda letras sincronizadas junto a tus archivos locales.",
                "Ver detalles en la pantalla de inicio."
            ),
            parsed["en"]
        )
    }

    @Test
    fun explicitMarkerTakesPrecedenceOverMarkdownBullets() {
        val body = """
            <!-- levyra-highlights {"en":["English note"],"es":["Nota en español"]} -->
            - Markdown bullet ignored
        """.trimIndent()

        val parsed = releaseNoteHighlights(body)
        assertEquals(listOf("English note"), parsed["en"])
        assertEquals(listOf("Nota en español"), parsed["es"])
    }

    @Test
    fun brokenMarkerStillReturnsEmptyMap() {
        assertTrue(releaseNoteHighlights("<!-- levyra-highlights {broken -->\n- Fallback").isEmpty())
    }
}
