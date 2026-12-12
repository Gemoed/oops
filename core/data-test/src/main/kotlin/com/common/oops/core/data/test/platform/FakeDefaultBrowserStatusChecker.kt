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
package com.common.oops.core.data.test.platform

import android.content.Intent
import com.common.oops.core.data.platform.DefaultBrowserStatusChecker
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeDefaultBrowserStatusChecker @Inject constructor() : DefaultBrowserStatusChecker {
    var isDefault: Boolean = false
    var dynamicColorSupported: Boolean = true
    var rolePromptAvailable: Boolean = true
    var requestIntent: Intent = Intent("oops.test.ROLE_BROWSER")
    var fallbackSettingsIntent: Intent = Intent("oops.test.DEFAULT_APPS_SETTINGS")
    var lastAllowRolePromptArg: Boolean? = null

    override fun isDefaultBrowser(): Boolean = isDefault

    override fun supportsDynamicColor(): Boolean = dynamicColorSupported

    override fun canRequestDefaultBrowserRole(): Boolean = rolePromptAvailable && !isDefault

    override fun createRequestDefaultBrowserIntent(allowRolePrompt: Boolean): Intent {
        lastAllowRolePromptArg = allowRolePrompt
        return if (allowRolePrompt && canRequestDefaultBrowserRole()) {
            requestIntent
        } else {
            fallbackSettingsIntent
        }
    }
}
