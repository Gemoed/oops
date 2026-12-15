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

internal fun MacrobenchmarkScope.dismissOnboardingIfPresent() {
    repeat(6) {
        if (device.findObject(By.desc("Settings")) != null ||
            device.findObject(By.text("Search or enter an address")) != null ||
            device.findObject(By.descContains("Open tabs")) != null
        ) {
            return
        }
        device.findObject(By.text("Skip"))?.let {
            it.click()
            device.waitForIdle()
            return
        }
        device.findObject(By.text("Let's go"))?.let {
            it.click()
            device.waitForIdle()
            return@repeat
        }
        device.findObject(By.text("Try it"))?.let {
            device.findObject(By.text("Wikipedia"))?.click()
            device.waitForIdle()
        }
        device.findObject(By.text("Next"))?.let {
            it.click()
            device.waitForIdle()
            return@repeat
        }
        device.waitForIdle()
    }
}

internal fun MacrobenchmarkScope.openSearchSheet() {
    dismissOnboardingIfPresent()
    val trigger = device.wait(Until.findObject(By.desc("New tab or search")), 1_500L)
        ?: device.findObject(By.text("Search or enter an address"))
    trigger?.click()
    device.wait(Until.hasObject(By.clazz("android.widget.EditText")), UI_TIMEOUT_MS)
}

internal fun MacrobenchmarkScope.openTabSwitcher() {
    dismissOnboardingIfPresent()
    var tabsButton = device.wait(Until.findObject(By.descContains("Open tabs")), 1_500L)
    if (tabsButton == null) {
        device.pressBack()
        tabsButton = device.wait(Until.findObject(By.descContains("Open tabs")), UI_TIMEOUT_MS)
    }
    tabsButton?.click()
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.openSettingsRoot() {
    if (device.findObject(By.text("Search settings")) != null) return

    dismissOnboardingIfPresent()

    var settingsButton = device.wait(Until.findObject(By.desc("Settings")), 1_500L)
    if (settingsButton == null) {
        device.pressBack()
        settingsButton = device.wait(Until.findObject(By.desc("Settings")), UI_TIMEOUT_MS)
    }
    if (settingsButton != null) {
        settingsButton.click()
    } else {
        val moreOptions = device.wait(Until.findObject(By.desc("Page options")), UI_TIMEOUT_MS)
            ?: device.findObject(By.descContains("Options"))
        moreOptions?.click()
        device.wait(Until.findObject(By.text("Settings")), UI_TIMEOUT_MS)?.click()
    }
    device.wait(Until.hasObject(By.text("Search settings")), UI_TIMEOUT_MS)
}

internal fun MacrobenchmarkScope.scrollToAndClickText(text: String) {
    var target = device.findObject(By.text(text))
    var attempts = 0
    while (target == null && attempts < 5) {
        val scrollable = device.findObject(By.scrollable(true)) ?: break
        scrollable.scroll(Direction.DOWN, 0.8f)
        device.waitForIdle()
        target = device.findObject(By.text(text))
        attempts++
    }
    target?.click()
    device.waitForIdle()
}
