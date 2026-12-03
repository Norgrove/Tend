package com.norgrove.tend

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.nav.TendRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @javax.inject.Inject lateinit var shares: com.norgrove.tend.capture.ShareInbox

    /** Set when a notification asks for a screen, like Sunday's Sennight. */
    private val open = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        open.value = intent.getStringExtra(com.norgrove.tend.notify.Notifications.EXTRA_OPEN)
        takeShare(intent)
    }

    /** A photo or link shared from another app: it waits for the capture sheet. */
    private fun takeShare(intent: android.content.Intent?) {
        val share = com.norgrove.tend.capture.ShareInbox.read(intent) ?: return
        shares.pending.value = share
        open.value = com.norgrove.tend.capture.ShareInbox.OPEN
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            open.value = intent.getStringExtra(com.norgrove.tend.notify.Notifications.EXTRA_OPEN)
            takeShare(intent)
        }
        setContent {
            TendTheme {
                TendRoot(open = open.value, onOpened = { open.value = null })
            }
        }
    }
}
