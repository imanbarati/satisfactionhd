package com.example

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.network.NetworkModule
import com.example.ui.ArchiveSoundApp
import com.example.ui.ArchiveViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ArchiveViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NetworkModule.init(applicationContext)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)
        setContent { ArchiveSoundApp(viewModel = viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    // Smart TV Box / Xiaomi Mi Box / Bluetooth Media Remote key handling
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                viewModel.togglePlayPause(); return true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> { viewModel.skipNext(); return true }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { viewModel.skipPrevious(); return true }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { viewModel.seekForward15s(); return true }
            KeyEvent.KEYCODE_MEDIA_REWIND -> { viewModel.seekBackward15s(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleIncomingShareIntent(incoming: Intent?) {
        if (incoming?.action == Intent.ACTION_SEND && incoming.type == "text/plain") {
            viewModel.handleSharedText(incoming.getStringExtra(Intent.EXTRA_TEXT))
        }
    }
}
