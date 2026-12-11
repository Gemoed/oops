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
package com.common.lore.core.browser.internal.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class AndroidNetworkMeteredChecker @Inject constructor(
    @ApplicationContext context: Context,
) : NetworkMeteredChecker {

    @Volatile
    private var metered: Boolean = false
    private val registered = AtomicBoolean(false)
    private val connectivityManager: ConnectivityManager? = context.getSystemService()

    init {
        registerCallbackIfNeeded()
    }

    override fun isMeteredConnection(): Boolean {
        registerCallbackIfNeeded()
        return metered
    }

    private fun registerCallbackIfNeeded() {
        val manager = connectivityManager ?: return
        if (!registered.compareAndSet(false, true)) return
        runCatching {
            val activeCaps = manager.getNetworkCapabilities(manager.activeNetwork)
            if (activeCaps != null) {
                metered = !activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            }
            manager.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        metered = !networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                    }

                    override fun onLost(network: Network) {
                        metered = false
                    }
                },
            )
        }.onFailure {
            registered.set(false)
        }
    }
}
