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
package com.common.lore.feature.settings.impl

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.common.lore.core.model.data.AppIconVariant
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

interface AppIconManager {
    fun applyIcon(variant: AppIconVariant)
}

@Singleton
internal class AndroidAppIconManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppIconManager {

    override fun applyIcon(variant: AppIconVariant) {
        val packageManager = context.packageManager
        val packageName = context.packageName
        AppIconVariant.entries.forEach { entry ->
            val componentName = ComponentName(packageName, entry.aliasClassName())
            val state = if (entry == variant) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                packageManager.setComponentEnabledSetting(
                    componentName,
                    state,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }

    private fun AppIconVariant.aliasClassName(): String = when (this) {
        AppIconVariant.DEFAULT -> "com.common.lore.MainActivityDefault"
        AppIconVariant.LIGHT -> "com.common.lore.MainActivityLight"
        AppIconVariant.DARK -> "com.common.lore.MainActivityDark"
        AppIconVariant.MONOCHROME -> "com.common.lore.MainActivityMonochrome"
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AppIconModule {
    @Binds
    abstract fun bindAppIconManager(impl: AndroidAppIconManager): AppIconManager
}
