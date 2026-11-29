package com.norgrove.tend.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

const val PACKAGE = "com.norgrove.tend"

/** First run: tap through setup with the seed week, so Today is there to measure. */
fun MacrobenchmarkScope.passSetupIfShown() {
    if (device.wait(Until.hasObject(By.text("Start")), 3_000)) {
        device.findObject(By.text("Start")).click()
        repeat(2) {
            device.wait(Until.hasObject(By.text("Next")), 2_000)
            device.findObject(By.text("Next"))?.click()
        }
        device.wait(Until.hasObject(By.text("Not now")), 2_000)
        device.findObject(By.text("Not now"))?.click() ?: device.findObject(By.text("Next"))?.click()
        device.wait(Until.hasObject(By.text("Open Today")), 2_000)
        device.findObject(By.text("Open Today"))?.click()
        // The notification permission dialog, if it appears.
        device.wait(Until.hasObject(By.textContains("Allow")), 2_000)
        device.findObject(By.textContains("Allow"))?.click()
    }
}

/** Waits for Today, then scrolls it and back. */
fun MacrobenchmarkScope.useToday() {
    device.wait(Until.hasObject(By.desc("Settings")), 5_000)
    val list = device.findObject(By.scrollable(true)) ?: return
    list.setGestureMargin(device.displayWidth / 5)
    list.fling(Direction.DOWN)
    device.waitForIdle()
    list.fling(Direction.UP)
    device.waitForIdle()
}
