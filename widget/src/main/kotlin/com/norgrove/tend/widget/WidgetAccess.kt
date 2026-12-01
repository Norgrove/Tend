package com.norgrove.tend.widget

import android.content.Context
import android.content.Intent
import com.norgrove.tend.data.TendRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/** Widgets aren't built by Hilt, so they ask for what they need here. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun repository(): TendRepository
    fun clock(): Clock
}

internal fun Context.widgetEntry(): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/** Opens Tend where it was. */
internal fun Context.openAppIntent(): Intent =
    (packageManager.getLaunchIntentForPackage(packageName) ?: Intent()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
