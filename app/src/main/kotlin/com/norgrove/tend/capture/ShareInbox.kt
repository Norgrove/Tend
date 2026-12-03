package com.norgrove.tend.capture

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Something shared to Tend from another app, waiting for the capture sheet. */
sealed interface IncomingShare {
    data class Words(val text: String?, val subject: String?) : IncomingShare
    data class Photo(val uri: Uri, val text: String?) : IncomingShare
}

/**
 * Holds one share until the capture sheet picks it up. Sharing only ever makes a thought: it
 * opens the same sheet as the capture button, with the photo or link already in it.
 */
@Singleton
class ShareInbox @Inject constructor() {
    companion object {
        /** Asks the main screen to come forward for a share. */
        const val OPEN = "share"

        fun read(intent: Intent?): IncomingShare? {
            if (intent?.action != Intent.ACTION_SEND) return null
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            val type = intent.type.orEmpty()
            if (type.startsWith("image/")) {
                val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: return null
                return IncomingShare.Photo(uri, text)
            }
            if (text.isNullOrBlank()) return null
            return IncomingShare.Words(text, intent.getStringExtra(Intent.EXTRA_SUBJECT))
        }
    }

    val pending = MutableStateFlow<IncomingShare?>(null)
}
