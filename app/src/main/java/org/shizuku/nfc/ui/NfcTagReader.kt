package org.shizuku.nfc.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.NfcManager
import android.nfc.Tag
import android.nfc.tech.Ndef
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

internal enum class NfcReaderState(val message: String) {
    STOPPED("读取已停止"),
    UNAVAILABLE("此设备不支持 NFC 读卡"),
    DISABLED("NFC 未开启，请在系统设置中开启 NFC"),
    PAUSED("回到应用前台后继续读取"),
    SCANNING("请将 NFC 标签靠近手机感应区，可连续读取不同标签")
}

private fun readDiscoveredNdef(tag: Tag): Result<NdefMessage> {
    val ndef = Ndef.get(tag) ?: return Result.failure(
        IllegalArgumentException("此标签没有可读取的 NDEF 数据（${tag.techList.joinToString { it.substringAfterLast('.') }}）")
    )
    // Reader mode performs the NDEF check; use the complete message from discovery.
    // Do not skip the check, probe protected sectors, or write anything to the tag.
    val message = ndef.cachedNdefMessage ?: return Result.failure(
        IllegalArgumentException("标签支持 NDEF，但尚未写入内容")
    )
    return Result.success(message)
}

@Composable
internal fun rememberNfcTagReader(
    enabled: Boolean,
    onRead: (Result<NdefMessage>) -> Unit
): NfcReaderState {
    val activity = LocalActivity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val adapter = remember(activity) { activity?.getSystemService(NfcManager::class.java)?.defaultAdapter }
    val currentOnRead by rememberUpdatedState(onRead)
    var state by remember { mutableStateOf(NfcReaderState.STOPPED) }

    DisposableEffect(enabled, activity, adapter, lifecycle) {
        val session = NfcReadSession()
        var readerEnabled = false

        fun stopReader() {
            session.stop()
            if (readerEnabled) {
                adapter?.disableReaderMode(activity)
                readerEnabled = false
            }
        }

        fun updateReader() {
            stopReader()
            state = when {
                !enabled -> NfcReaderState.STOPPED
                activity == null || adapter == null -> NfcReaderState.UNAVAILABLE
                !adapter.isEnabled -> NfcReaderState.DISABLED
                !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> NfcReaderState.PAUSED
                else -> {
                    val token = session.start()
                    adapter.enableReaderMode(activity, { tag ->
                        val result = readDiscoveredNdef(tag)
                        activity.runOnUiThread {
                            if (session.accepts(token)) currentOnRead(result)
                        }
                    }, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                        NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or
                        NfcAdapter.FLAG_READER_NFC_BARCODE, null)
                    readerEnabled = true
                    NfcReaderState.SCANNING
                }
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> updateReader()
                Lifecycle.Event.ON_PAUSE -> {
                    stopReader()
                    if (enabled) state = NfcReaderState.PAUSED
                }
                else -> Unit
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) updateReader()
            }
        }
        val observeAdapter = enabled && activity != null && adapter != null
        if (observeAdapter) {
            ContextCompat.registerReceiver(
                activity, receiver, IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
        }
        lifecycle.addObserver(observer)
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) updateReader()
        onDispose {
            lifecycle.removeObserver(observer)
            if (observeAdapter) activity.unregisterReceiver(receiver)
            stopReader()
        }
    }
    return state
}
