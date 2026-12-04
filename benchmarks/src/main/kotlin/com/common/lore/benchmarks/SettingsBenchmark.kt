/*
 * Copyright 2026 Lore Project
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
package com.common.lore.benchmarks

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TARGET_PACKAGE = "com.common.lore"
private const val UI_TIMEOUT_MS = 5_000L

@RunWith(AndroidJUnit4::class)
class SettingsBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startupToSettings() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.Partial(),
    ) {
        pressHome()
        startActivityAndWait()
        openSettingsRoot()
    }

    @Test
    fun scrollOpenSourceLicenses() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            openSettingsRoot()
        },
    ) {
        scrollToAndClickText("About & support")
        scrollToAndClickText("Open source licenses")
        device.wait(Until.hasObject(By.scrollable(true)), UI_TIMEOUT_MS)
        val list = device.findObject(By.scrollable(true))
        list?.let {
            it.setGestureMargin(device.displayWidth / 5)
            it.fling(Direction.DOWN)
            device.waitForIdle()
            it.fling(Direction.UP)
            device.waitForIdle()
        }
    }

    @Test
    fun settingsSearchTyping() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            openSettingsRoot()
        },
    ) {
        val searchTrigger = device.wait(
            Until.findObject(By.text("Search settings")),
            UI_TIMEOUT_MS,
        )
        searchTrigger?.click()
        device.waitForIdle()

        val queries = listOf("dns", "https", "cookies", "autoplay", "licenses")
        for (query in queries) {
            val editText = device.wait(
                Until.findObject(By.clazz("android.widget.EditText")),
                UI_TIMEOUT_MS,
            )
            editText?.text = query
            device.waitForIdle()
        }

        val clearButton = device.findObject(By.descContains("Clear"))
        clearButton?.click()
        device.waitForIdle()
    }

    @Test
    fun navigateCompactSubPages() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            openSettingsRoot()
        },
    ) {
        scrollToAndClickText("Secure connections")
        device.wait(Until.hasObject(By.text("HTTPS-Only Mode")), UI_TIMEOUT_MS)
        device.findObject(By.text("HTTPS-Only Mode"))?.click()
        device.wait(Until.hasObject(By.checkable(true)), UI_TIMEOUT_MS)
        device.findObject(By.checkable(true))?.click()
        device.waitForIdle()
        device.findObject(By.checkable(true))?.click()
        device.waitForIdle()
        device.pressBack()
        device.wait(Until.hasObject(By.text("DNS over HTTPS")), UI_TIMEOUT_MS)
        device.findObject(By.text("DNS over HTTPS"))?.click()
        device.waitForIdle()
        device.pressBack()
        device.pressBack()

        scrollToAndClickText("Appearance & behavior")
        device.waitForIdle()
        device.pressBack()

        scrollToAndClickText("Tabs & links")
        device.waitForIdle()
        device.pressBack()
    }

    private fun MacrobenchmarkScope.openSettingsRoot() {
        if (device.findObject(By.text("Search settings")) != null) return

        dismissOnboardingIfPresent()

        var settingsButton = device.wait(Until.findObject(By.desc("Settings")), 1_500L)
        if (settingsButton == null) {
            // Dismiss auto-focused omnibox/IME if Browser home opened in search mode.
            device.pressBack()
            settingsButton = device.wait(Until.findObject(By.desc("Settings")), UI_TIMEOUT_MS)
        }
        if (settingsButton != null) {
            settingsButton.click()
        } else {
            val moreOptions = device.wait(
                Until.findObject(By.descContains("Options")),
                UI_TIMEOUT_MS,
            ) ?: device.findObject(By.descContains("Menu"))
            moreOptions?.click()
            val menuSettings = device.wait(
                Until.findObject(By.text("Settings")),
                UI_TIMEOUT_MS,
            )
            menuSettings?.click()
        }
        device.wait(Until.hasObject(By.text("Search settings")), UI_TIMEOUT_MS)
    }

    private fun MacrobenchmarkScope.dismissOnboardingIfPresent() {
        repeat(6) {
            if (device.findObject(By.desc("Settings")) != null ||
                device.findObject(By.text("Search or enter an address")) != null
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

    private fun MacrobenchmarkScope.scrollToAndClickText(text: String) {
        var target = device.findObject(By.text(text))
        var attempts = 0
        while (target == null && attempts < 4) {
            val scrollable = device.findObject(By.scrollable(true)) ?: break
            scrollable.scroll(Direction.DOWN, 0.8f)
            device.waitForIdle()
            target = device.findObject(By.text(text))
            attempts++
        }
        target?.click()
        device.waitForIdle()
    }
}
