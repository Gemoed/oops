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

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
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
        device.wait(Until.hasObject(By.pkg(TARGET_PACKAGE).scrollable(true)), UI_TIMEOUT_MS)
        device.findObject(By.pkg(TARGET_PACKAGE).scrollable(true))?.let {
            it.setGestureMargin(device.displayWidth / 5)
            it.fling(Direction.DOWN)
            device.waitForIdle()
        }
        device.findObject(By.pkg(TARGET_PACKAGE).scrollable(true))?.let {
            it.setGestureMargin(device.displayWidth / 5)
            it.fling(Direction.UP)
            device.waitForIdle()
        }
        repeat(3) {
            if (device.findObject(By.pkg(TARGET_PACKAGE).text("Privacy")) != null ||
                device.findObject(By.pkg(TARGET_PACKAGE).text("General")) != null
            ) {
                return@repeat
            }
            device.pressBack()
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
            Until.findObject(By.pkg(TARGET_PACKAGE).clazz("android.widget.EditText")),
            UI_TIMEOUT_MS,
        ) ?: device.findObject(By.pkg(TARGET_PACKAGE).text("Search settings"))
        searchTrigger?.click()
        device.waitForIdle()

        val queries = listOf("dns", "https", "cookies", "autoplay", "licenses")
        for (query in queries) {
            val editText = device.wait(
                Until.findObject(By.pkg(TARGET_PACKAGE).clazz("android.widget.EditText")),
                UI_TIMEOUT_MS,
            )
            editText?.text = query
            device.waitForIdle()
        }

        val clearButton = device.findObject(By.pkg(TARGET_PACKAGE).descContains("Clear"))
        clearButton?.click()
        device.waitForIdle()
        device.findObject(By.pkg(TARGET_PACKAGE).desc("Back"))?.click()
        device.waitForIdle()
        repeat(2) {
            if (device.findObject(By.pkg(TARGET_PACKAGE).text("Privacy")) != null) {
                return@repeat
            }
            device.pressBack()
            device.waitForIdle()
        }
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
}
