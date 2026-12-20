/*
 * Copyright 2026 Oops Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.common.oops.benchmarks

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

internal const val TARGET_PACKAGE = "com.common.oops"
internal const val UI_TIMEOUT_MS = 5_000L

/**
 * Broadcasts the benchmark-only stress seeder when this benchmark APK exposes it.
 * Safe no-op for builds without the benchmark-only receiver (e.g. other variants).
 */
internal fun MacrobenchmarkScope.seedBenchmarkStressDatasetIfAvailable() {
    val command = "am broadcast " +
        "-a com.common.oops.benchmark.ACTION_SEED_STRESS_DATASET " +
        "-n $TARGET_PACKAGE/com.common.oops.benchmark.BenchmarkDatasetSeederReceiver " +
        "--ei open_tabs 50 --ei history_entries 1000 --ei archive_items 100 " +
        "--ei downloads 50 --ei port 8765 --es seed oops-stress-50-1000-100-50"
    val output = runCatching { device.executeShellCommand(command) }.getOrNull().orEmpty()
    if (output.contains("Broadcast completed")) {
        Thread.sleep(2_500L)
    }
}

internal fun MacrobenchmarkScope.scrollVisibleListDown(steps: Int = 2) {
    repeat(steps) {
        val scrollable = device.findObject(By.pkg(TARGET_PACKAGE).scrollable(true)) ?: return@repeat
        scrollable.setGestureMargin(device.displayWidth / 5)
        scrollable.scroll(Direction.DOWN, 0.8f)
        device.waitForIdle()
    }
}

internal fun MacrobenchmarkScope.dismissOnboardingIfPresent() {
    repeat(10) {
        if (device.findObject(By.pkg(TARGET_PACKAGE).desc("Settings")) != null ||
            device.findObject(By.pkg(TARGET_PACKAGE).text("Search or enter an address")) != null ||
            device.findObject(By.pkg(TARGET_PACKAGE).descContains("Open tabs")) != null ||
            device.findObject(By.pkg(TARGET_PACKAGE).desc("New tab or search")) != null
        ) {
            return
        }
        val skipOrLater = device.findObject(By.pkg(TARGET_PACKAGE).text("Maybe later"))
            ?: device.findObject(By.pkg(TARGET_PACKAGE).text("Skip"))
        if (skipOrLater != null) {
            skipOrLater.click()
            device.wait(Until.hasObject(By.pkg(TARGET_PACKAGE).desc("New tab or search")), 2_000L)
            device.waitForIdle()
            return
        }
        val advance = device.findObject(By.pkg(TARGET_PACKAGE).text("Get in"))
            ?: device.findObject(By.pkg(TARGET_PACKAGE).text("Show me"))
            ?: device.findObject(By.pkg(TARGET_PACKAGE).text("Keep going"))
            ?: device.findObject(By.pkg(TARGET_PACKAGE).text("Let's go"))
            ?: device.findObject(By.pkg(TARGET_PACKAGE).text("Next"))
        if (advance != null) {
            advance.click()
            device.waitForIdle()
            return@repeat
        }
        device.wait(Until.findObject(By.pkg(TARGET_PACKAGE).text("Get in")), 500L)?.click()
        device.waitForIdle()
    }
}

internal fun MacrobenchmarkScope.openSearchSheet() {
    dismissOnboardingIfPresent()
    val trigger = device.wait(Until.findObject(By.pkg(TARGET_PACKAGE).desc("New tab or search")), 1_500L)
        ?: device.findObject(By.pkg(TARGET_PACKAGE).text("Search or enter an address"))
    trigger?.click()
    device.wait(Until.hasObject(By.pkg(TARGET_PACKAGE).clazz("android.widget.EditText")), UI_TIMEOUT_MS)
}

internal fun MacrobenchmarkScope.ensureActiveTab() {
    dismissOnboardingIfPresent()
    if (device.findObject(By.pkg(TARGET_PACKAGE).desc("Page options")) != null ||
        device.findObject(By.pkg(TARGET_PACKAGE).descContains("Open tabs")) != null
    ) {
        return
    }
    openSearchSheet()
    val editText = device.wait(
        Until.findObject(By.pkg(TARGET_PACKAGE).clazz("android.widget.EditText")),
        UI_TIMEOUT_MS,
    )
    editText?.text = "about:blank"
    device.pressEnter()
    device.wait(Until.hasObject(By.pkg(TARGET_PACKAGE).desc("Page options")), UI_TIMEOUT_MS)
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.openTabSwitcher() {
    dismissOnboardingIfPresent()
    if (device.findObject(By.pkg(TARGET_PACKAGE).desc("Archived tabs")) != null) {
        return
    }
    var tabsButton = device.wait(Until.findObject(By.pkg(TARGET_PACKAGE).descContains("Open tabs")), 1_500L)
    if (tabsButton == null && device.findObject(By.pkg(TARGET_PACKAGE).desc("Archived tabs")) == null) {
        device.pressBack()
        tabsButton = device.wait(Until.findObject(By.pkg(TARGET_PACKAGE).descContains("Open tabs")), UI_TIMEOUT_MS)
    }
    tabsButton?.click()
    device.wait(Until.hasObject(By.pkg(TARGET_PACKAGE).desc("Archived tabs")), UI_TIMEOUT_MS)
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.openSettingsRoot() {
    val isSettingsRootVisible = {
        device.findObject(By.pkg(TARGET_PACKAGE).text("Search settings")) != null ||
            device.findObject(By.pkg(TARGET_PACKAGE).text("Privacy")) != null ||
            device.findObject(By.pkg(TARGET_PACKAGE).text("General")) != null ||
            device.findObject(By.pkg(TARGET_PACKAGE).text("About & support")) != null
    }
    if (isSettingsRootVisible()) return

    dismissOnboardingIfPresent()
    repeat(4) {
        if (isSettingsRootVisible() ||
            device.findObject(By.pkg(TARGET_PACKAGE).desc("Settings")) != null ||
            device.findObject(By.pkg(TARGET_PACKAGE).descContains("Open tabs")) != null
        ) {
            return@repeat
        }
        device.pressBack()
        device.waitForIdle()
    }
    if (isSettingsRootVisible()) return

    if (device.findObject(By.pkg(TARGET_PACKAGE).desc("Settings")) == null) {
        openTabSwitcher()
    }
    device.wait(Until.findObject(By.pkg(TARGET_PACKAGE).desc("Settings")), UI_TIMEOUT_MS)?.click()
    device.wait(Until.hasObject(By.pkg(TARGET_PACKAGE).text("Search settings")), UI_TIMEOUT_MS)
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.scrollToAndClickText(text: String): Boolean {
    var target = device.findObject(By.pkg(TARGET_PACKAGE).text(text))
    var attempts = 0
    while (target == null && attempts < 4) {
        val scrollable = device.findObject(By.pkg(TARGET_PACKAGE).scrollable(true)) ?: break
        scrollable.setGestureMargin(device.displayWidth / 5)
        scrollable.scroll(Direction.DOWN, 0.8f)
        device.waitForIdle()
        target = device.findObject(By.pkg(TARGET_PACKAGE).text(text))
        attempts++
    }
    target?.click()
    device.waitForIdle()
    return target != null
}

internal fun MacrobenchmarkScope.openDownloadsScreen() {
    ensureActiveTab()
    var pageOptions = device.wait(Until.findObject(By.pkg(TARGET_PACKAGE).desc("Page options")), 1_500L)
        ?: device.findObject(By.pkg(TARGET_PACKAGE).descContains("Options"))
    if (pageOptions == null) {
        device.pressBack()
        pageOptions = device.wait(Until.findObject(By.pkg(TARGET_PACKAGE).desc("Page options")), UI_TIMEOUT_MS)
            ?: device.findObject(By.pkg(TARGET_PACKAGE).descContains("Options"))
    }
    pageOptions?.click()
    val downloadsItem = device.wait(Until.findObject(By.pkg(TARGET_PACKAGE).text("Downloads")), UI_TIMEOUT_MS)
    downloadsItem?.click()
    // Wait for the menu to dismiss and Downloads screen content (Today / No downloads) to appear.
    device.wait(Until.gone(By.pkg(TARGET_PACKAGE).desc("Page options")), UI_TIMEOUT_MS)
    device.waitForIdle()
}
