package org.shizuku.nfc.ui

/** Main-thread ownership of tag callbacks across pause, resume and source changes. */
internal class NfcReadSession {
    private var generation = 0
    private var active = false

    fun start(): Int {
        generation += 1
        active = true
        return generation
    }

    fun stop() {
        active = false
    }

    fun accepts(token: Int): Boolean = active && token == generation
}
