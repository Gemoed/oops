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
package com.common.lore.core.browser.internal

import com.common.lore.core.model.browser.BrowserSessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.GeckoSession

internal class LoreProgressDelegate(
    private val controller: GeckoBrowserController,
    private val sessionState: MutableStateFlow<BrowserSessionState>,
) : GeckoSession.ProgressDelegate {

    override fun onPageStart(session: GeckoSession, url: String) {
        controller.pageLoadingUrl = url
        if (controller.isInitialLoad && url == ABOUT_BLANK) return

        sessionState.update { state ->
            state.copy(
                isLoading = true,
                progress = PROGRESS_START,
                error = null,
            )
        }
    }

    override fun onProgressChange(session: GeckoSession, progress: Int) {
        if (controller.isInitialLoad && controller.pageLoadingUrl == ABOUT_BLANK) return

        sessionState.update { state ->
            state.copy(progress = progress.coerceIn(0, PROGRESS_STOP))
        }
    }

    override fun onPageStop(session: GeckoSession, success: Boolean) {
        if (controller.isInitialLoad && controller.pageLoadingUrl == ABOUT_BLANK) return

        sessionState.update { state ->
            state.copy(
                isLoading = false,
                progress = PROGRESS_STOP,
            )
        }
    }

    override fun onSecurityChange(
        session: GeckoSession,
        securityInfo: GeckoSession.ProgressDelegate.SecurityInformation,
    ) {
        if (controller.isInitialLoad && securityInfo.origin?.startsWith(MOZ_NULL_PRINCIPAL) == true) {
            return
        }

        sessionState.update { state ->
            state.copy(isSecure = securityInfo.isSecure)
        }
    }

    private companion object {
        const val ABOUT_BLANK = "about:blank"
        const val MOZ_NULL_PRINCIPAL = "moz-nullprincipal:"
        const val PROGRESS_START = 1
        const val PROGRESS_STOP = 100
    }
}
