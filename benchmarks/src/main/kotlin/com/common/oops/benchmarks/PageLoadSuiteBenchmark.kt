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
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Covers the remaining 046 page-loading journeys that are not exercised by
 * [NavigationFeedbackBenchmark] or [SearchSubmitBenchmark]: explicit reload, rapid navigation
 * cancellation, private-mode isolation, and the live-web smoke/relaunch set.
 */
@RunWith(AndroidJUnit4::class)
class PageLoadSuiteBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private data class LiveSite(
        val slug: String,
        val url: String,
        val settleMs: Long,
    )

    @Test
    fun explicitReload() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            dismissOnboardingIfPresent()
            openFixturePage("/dynamic-etag?v=1")
            if (!waitForFixtureText("Dynamic ETag Fixture", 15_000L)) {
                throw AssertionError("Dynamic ETag fixture did not load before reload")
            }
            device.waitForIdle()
            openPageOptionsSheet()
        },
    ) {
        measureStep("explicit_reload", "reload_to_complete") {
            val reload = device.wait(
                Until.findObject(By.pkg(TARGET_PACKAGE).desc("Reload page")),
                UI_TIMEOUT_MS,
            ) ?: throw AssertionError("Reload page action was not visible")
            reload.click()
            device.waitForIdle()
        }
        Thread.sleep(250)
        if (!device.hasObject(By.pkg(TARGET_PACKAGE).text("Dynamic ETag Fixture"))) {
            throw AssertionError("Dynamic ETag fixture was not restored after reload")
        }
    }

    @Test
    fun rapidNavCancel() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            dismissOnboardingIfPresent()
            openFixturePage("/rapid-nav")
            if (!waitForFixtureText("Rapid Navigation Fixture", 15_000L)) {
                throw AssertionError("Rapid navigation fixture did not load")
            }
            device.waitForIdle()
            Thread.sleep(500)
        },
    ) {
        measureStep("rapid_nav_cancel", "slow_to_final_cancel") {
            tapFixtureTextAtVisualBounds("Start rapid navigation")
        }
        if (!waitForFixtureText("Oops Fixture third", 15_000L)) {
            throw AssertionError("Rapid navigation did not reach final destination")
        }
        Thread.sleep(1_500)
        if (device.hasObject(By.pkg(TARGET_PACKAGE).text("Oops Fixture slow"))) {
            throw AssertionError("Superseded slow page overwrote final destination")
        }
        if (!device.hasObject(By.pkg(TARGET_PACKAGE).text("Oops Fixture third"))) {
            throw AssertionError("Final destination did not remain active after superseded responses")
        }
    }

    @Test
    fun privateModeIsolation() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            dismissOnboardingIfPresent()
        },
    ) {
        openSearchSheet()
        ensurePrivateModeInSearchSheet()
        measureStep("private_mode_isolation", "private_url_commit_to_visible") {
            typeUrlAndCommit(fixtureUrl("/page/basic?private_probe=SECRET_PRIVATE_PROBE"))
        }
        if (!waitForFixtureText("Oops Fixture basic", 15_000L)) {
            throw AssertionError("Private fixture destination did not load")
        }
    }

    @Test
    fun liveSmokeSet() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 2,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            dismissOnboardingIfPresent()
        },
    ) {
        for (site in LIVE_SITES) {
            measureStep("live_smoke_set", "first_visit_${site.slug}") {
                openSearchSheet()
                typeUrlAndCommit(site.url)
                device.waitForIdle()
                Thread.sleep(site.settleMs)
            }
            measureStep("live_smoke_set", "repeat_visit_${site.slug}") {
                openSearchSheet()
                typeUrlAndCommit(site.url)
                device.waitForIdle()
                Thread.sleep(site.settleMs)
            }
        }
    }

    @Test
    fun liveRelaunchSmoke() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 3,
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            startActivityAndWait()
            dismissOnboardingIfPresent()
            openSearchSheet()
            typeUrlAndCommit(LIVE_RELAUNCH_URL)
            if (!waitForFixtureText("Example Domain", 20_000L)) {
                throw AssertionError("Live example.com did not load before relaunch")
            }
            device.waitForIdle()
            runCatching { device.executeShellCommand("am force-stop $TARGET_PACKAGE") }
        },
    ) {
        measureStep("live_smoke_set", "relaunch_lightweight_example_com") {
            startActivityAndWait()
            dismissSearchSheetIfOpen()
            if (!waitForFixtureText("Example Domain", 20_000L)) {
                throw AssertionError("Live relaunch did not restore/load example.com")
            }
            device.waitForIdle()
        }
    }

    private companion object {
        const val LIVE_RELAUNCH_URL = "https://example.com/"
        val LIVE_SITES = listOf(
            LiveSite("lightweight_example", "https://example.com/", 2_000L),
            LiveSite("content_rich_wikipedia", "https://en.wikipedia.org/wiki/Web_browser", 2_500L),
            LiveSite("media_heavy_bbc", "https://www.bbc.com/news", 3_500L),
            LiveSite("redirect_heavy_google", "https://google.com/", 2_500L),
        )
    }
}
