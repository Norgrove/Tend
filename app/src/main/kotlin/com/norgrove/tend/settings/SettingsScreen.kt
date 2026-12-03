package com.norgrove.tend.settings

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.norgrove.tend.BuildConfig
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.health.SleepAccess
import com.norgrove.tend.data.health.SleepReader
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.GroupedRow
import com.norgrove.tend.design.components.PushedScreen
import com.norgrove.tend.design.components.SectionHeading
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.notify.Notifications
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.Cues
import com.norgrove.tend.rules.DayType
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onEditWeek: () -> Unit,
    onEditAnchor: (Long) -> Unit,
    onClaude: () -> Unit = {},
    vm: SettingsViewModel = hiltViewModel(),
) {
    val claudeLine by vm.claudeLine.collectAsStateWithLifecycle()
    val ui by vm.state.collectAsStateWithLifecycle()
    val sleep by vm.sleepAccess.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberTendHaptics()
    var confirmImport by remember { mutableStateOf(false) }
    var notificationsAllowed by remember { mutableStateOf(Notifications.canPost(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refreshSleep()
        notificationsAllowed = Notifications.canPost(context)
    }

    val sleepPermission = rememberLauncherForActivityResult(SleepReader.permissionContract()) { vm.onSleepGranted() }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed = Notifications.canPost(context)
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(vm::export)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::import)
    }

    val current = ui ?: return
    SettingsContent(
        ui = current,
        sleep = sleep,
        notificationsAllowed = notificationsAllowed,
        onBack = onBack,
        onEditWeek = onEditWeek,
        onEditAnchor = onEditAnchor,
        onConnectSleep = { sleepPermission.launch(SleepReader.PERMISSIONS) },
        onNudges = {
            if (it) haptics.toggleOn() else haptics.toggleOff()
            vm.setNudges(it)
        },
        onAllowNotifications = { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) },
        onNotificationSettings = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        },
        onExport = { exporter.launch("tend-${LocalDate.now()}.zip") },
        onImport = { confirmImport = true },
        claudeLine = claudeLine,
        onClaude = onClaude,
    )

    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("Import from a file?") },
            text = { Text("It replaces what's here with what's in the file.") },
            confirmButton = {
                TextButton(onClick = { confirmImport = false; importer.launch(arrayOf("application/zip", "application/json")) }) { Text("Choose file") }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Cancel") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
    message?.let {
        AlertDialog(
            onDismissRequest = vm::messageShown,
            text = { Text(it) },
            confirmButton = { TextButton(onClick = vm::messageShown) { Text("OK") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}


@Composable
fun SettingsContent(
    ui: SettingsUi,
    sleep: SleepAccess,
    notificationsAllowed: Boolean,
    onBack: () -> Unit,
    onEditWeek: () -> Unit,
    onEditAnchor: (Long) -> Unit,
    onConnectSleep: () -> Unit,
    onNudges: (Boolean) -> Unit,
    onAllowNotifications: () -> Unit,
    onNotificationSettings: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    claudeLine: String = "Off",
    onClaude: () -> Unit = {},
) {
    val s = ui
    PushedScreen(title = "Settings", onBack = onBack) {
        SectionHeading("Your week", inset = false, first = true)
        GroupedList {
            GroupedRow("Office and home days", detail = weekSummary(s.week.map { it.weekday to it.type }), onClick = onEditWeek)
            GroupedDivider()
            GroupedRow("Up on home days", detail = rampLine(s.ramp.homeTarget, s.ramp.goal))
        }

        SectionHeading("Anchors", inset = false)
        GroupedList {
            s.anchors.forEachIndexed { i, a ->
                if (i > 0) GroupedDivider()
                GroupedRow(a.name, detail = anchorLine(a), onClick = { onEditAnchor(a.id) })
            }
            if (s.anchors.isNotEmpty()) GroupedDivider()
            GroupedRow("New habit", onClick = { onEditAnchor(0L) })
        }

        SectionHeading("Sleep", inset = false)
        GroupedList {
            when (sleep) {
                SleepAccess.GRANTED -> GroupedRow("Health Connect", detail = "Reading wake times from your watch")
                SleepAccess.NOT_GRANTED -> GroupedRow("Health Connect", detail = "Not connected yet", onClick = onConnectSleep)
                SleepAccess.NEEDS_UPDATE -> GroupedRow("Health Connect", detail = "Needs an update from the Play Store")
                SleepAccess.UNAVAILABLE -> GroupedRow("Health Connect", detail = "Not on this phone")
            }
        }

        SectionHeading("Notifications", inset = false)
        GroupedList {
            GroupedRow(
                "Nudges",
                detail = "Silent, at the cue time. Never 22:30 to 7:00.",
                trailing = {
                    Switch(
                        checked = s.nudgesOn,
                        onCheckedChange = onNudges,
                        colors = SwitchDefaults.colors(),
                        modifier = Modifier.semantics { contentDescription = "Nudges" },
                    )
                },
            )
            if (s.nudgesOn && !notificationsAllowed) {
                GroupedDivider()
                GroupedRow("Allow notifications", detail = "So nudges can reach you", onClick = onAllowNotifications)
            }
            GroupedDivider()
            GroupedRow("Notification settings", onClick = onNotificationSettings)
        }

        SectionHeading("Claude", inset = false)
        GroupedList {
            GroupedRow("Claude", detail = claudeLine, onClick = onClaude)
        }

        SectionHeading("Export", inset = false)
        GroupedList {
            GroupedRow("Export everything", detail = "One file you can keep", onClick = onExport)
            GroupedDivider()
            GroupedRow("Import from a file", onClick = onImport)
        }

        SectionHeading("About", inset = false)
        GroupedList {
            GroupedRow("Tend", detail = "Version ${BuildConfig.VERSION_NAME}. Everything stays on this phone, unless you ask Claude.")
            GroupedDivider()
            GroupedRow("Fonts", detail = "Young Serif and Figtree, under the SIL Open Font License")
        }
        Spacer(Modifier.height(32.dp))
    }
}

fun weekSummary(days: List<Pair<Int, DayType>>): String {
    val office = days.filter { it.second == DayType.OFFICE }.map { DayOfWeek.of(it.first) }.toSet()
    return if (office.isEmpty()) "Home every weekday" else "Office on ${Copy.days(office)}"
}

fun rampLine(target: java.time.LocalTime, goal: java.time.LocalTime): String =
    if (target <= goal) Copy.time(target) else "${Copy.time(target)}, easing towards ${Copy.time(goal)}"

fun anchorLine(a: Anchor): String {
    val paused = a.pausedUntil?.takeIf { it.isAfter(LocalDate.now()) }
    if (paused != null) return Copy.pausedLine(paused)
    return "${Cues.label(a.cue)} · ${Copy.days(a.days)}"
}

@Composable
fun WeekScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    PushedScreen(title = "Your week", onBack = onBack) {
        val s = ui ?: return@PushedScreen
        Column {
            Text(
                "Office days are up at 6:30. Home days ease earlier, a little at a time.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            WeekPatternEditor(s.week, vm::saveDay)
        }
    }
}

