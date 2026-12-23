package org.shizuku.nfc.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcReadSessionTest {
    @Test
    fun leavingReaderPageRejectsQueuedTagResults() {
        val session = NfcReadSession()
        val token = session.start()
        assertTrue(session.accepts(token))
        session.stop()
        assertFalse(session.accepts(token))
    }

    @Test
    fun resumingReaderDoesNotAcceptResultsFromBeforePause() {
        val session = NfcReadSession()
        val previous = session.start()
        session.stop()
        val current = session.start()
        assertFalse(session.accepts(previous))
        assertTrue(session.accepts(current))
    }
}
