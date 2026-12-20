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
package com.common.oops.core.data.platform

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class DefaultBrowserStatusCheckerTest {

    @Test
    fun `pre-Q isDefaultBrowser requires exported activity matching app package`() {
        val context = RuntimeEnvironment.getApplication()
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val browseIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }

        val unexportedResolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = context.packageName
                name = "com.common.oops.UnexportedBrowserActivity"
                exported = false
            }
        }
        shadowPm.addResolveInfoForIntent(browseIntent, unexportedResolveInfo)
        val checker = AndroidDefaultBrowserStatusChecker(context)
        assertFalse(checker.isDefaultBrowser())

        shadowPm.removeResolveInfosForIntent(browseIntent, context.packageName)
        val exportedResolveInfo = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = context.packageName
                name = "com.common.oops.MainActivity"
                exported = true
            }
        }
        shadowPm.addResolveInfoForIntent(browseIntent, exportedResolveInfo)
        assertTrue(AndroidDefaultBrowserStatusChecker(context).isDefaultBrowser())
    }

    @Test
    fun `settings fallback intent targets manage default apps with default_browser highlight args`() {
        val context = RuntimeEnvironment.getApplication()
        val checker = AndroidDefaultBrowserStatusChecker(context)

        val intent = checker.createRequestDefaultBrowserIntent(allowRolePrompt = false)

        assertEquals(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, intent.action)
        assertEquals(
            AndroidDefaultBrowserStatusChecker.DEFAULT_BROWSER_APP_OPTION,
            intent.getStringExtra(AndroidDefaultBrowserStatusChecker.SETTINGS_SELECT_OPTION_KEY),
        )
        val args: Bundle? = intent.getBundleExtra(AndroidDefaultBrowserStatusChecker.SETTINGS_SHOW_FRAGMENT_ARGS)
        assertEquals(
            AndroidDefaultBrowserStatusChecker.DEFAULT_BROWSER_APP_OPTION,
            args?.getString(AndroidDefaultBrowserStatusChecker.SETTINGS_SELECT_OPTION_KEY),
        )
    }
}
