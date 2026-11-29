package com.norgrove.tend

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.design.components.PushedScreen

/** Shown by Health Connect when Jake asks why Tend wants sleep data. */
class SleepRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TendTheme {
                PushedScreen(title = "Your sleep", onBack = ::finish) {
                    Text(
                        "Tend reads when you woke up, nothing else. It uses it to ease your wake time earlier, " +
                            "30 minutes at a time, and never shows it as a score. It stays on your phone.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
