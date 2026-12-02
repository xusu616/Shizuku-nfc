package org.shizuku.nfc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NdefHexTest {
    @Test
    fun acceptsMixedCaseAndWhitespace() {
        assertArrayEquals(byteArrayOf(0xD1.toByte(), 0x01, 0x0A), decodeNdefHex("d1 01\n0A\t"))
    }

    @Test
    fun rejectsInvalidCharactersInsteadOfSilentlyChangingPayload() {
        assertThrows(IllegalArgumentException::class.java) { decodeNdefHex("D1zz01") }
    }

    @Test
    fun rejectsEmptyAndIncompleteBytes() {
        assertThrows(IllegalArgumentException::class.java) { decodeNdefHex(" \n") }
        assertThrows(IllegalArgumentException::class.java) { decodeNdefHex("D10") }
    }
}
