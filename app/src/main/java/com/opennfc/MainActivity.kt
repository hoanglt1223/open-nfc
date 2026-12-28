package com.opennfc

import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.opennfc.nfc.NfcCoordinator
import com.opennfc.ui.nav.OpenNfcNavHost
import com.opennfc.ui.theme.OpenNfcTheme

class MainActivity : ComponentActivity(), NfcAdapter.ReaderCallback {

    private val coordinator: NfcCoordinator get() = (application as OpenNfcApp).container.nfcCoordinator
    private var nfcAdapter: NfcAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        setContent {
            OpenNfcTheme {
                OpenNfcNavHost(
                    container = (application as OpenNfcApp).container,
                    nfcAvailable = nfcAdapter != null,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Reader mode is more reliable than foreground dispatch: it wins over the
        // system handler, skips platform sounds, and delivers tags on a worker thread.
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS
        runCatching { nfcAdapter?.enableReaderMode(this, this, flags, null) }
    }

    override fun onPause() {
        super.onPause()
        runCatching { nfcAdapter?.disableReaderMode(this) }
    }

    override fun onTagDiscovered(tag: Tag) {
        vibrate()
        coordinator.onTag(tag)
    }

    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }
}
