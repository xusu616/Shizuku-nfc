package org.shizuku.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NdefUriTest {
    @Test
    fun acceptsUrlsAndCustomSchemesWithoutChangingEscapes() {
        listOf("https://example.com/a?b=%2F", "alipay://nfc/app?id=123", "my-app+v2:中文", "tel:123").forEach {
            assertEquals(it, validateNdefUri("  $it\n"))
        }
    }

    @Test
    fun rejectsMissingSchemeEmptyPayloadAndEmbeddedWhitespace() {
        listOf("", "example.com", "://example.com", "1app:test", "https:", "app:hello world", "app:a\nb", "app:a\u0000b").forEach {
            assertThrows(IllegalArgumentException::class.java) { validateNdefUri(it) }
        }
    }
}
