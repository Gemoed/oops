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
package com.common.oops.core.browser.internal.extensions

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeckoForceDarkExtensionBridgeTest {

    @Test
    fun `default false does not install built-in extension when none exists`() {
        val transport = FakeForceDarkTransport(installedHandle = null)
        val bridge = GeckoForceDarkExtensionBridge(
            runOnMainThread = { it() },
            transport = transport,
        )

        bridge.setEnabled(false)

        assertEquals(0, transport.ensureBuiltInCalls)
        assertEquals(1, transport.findInstalledCalls)
        assertEquals(0, transport.enableCalls)
        assertEquals(0, transport.disableCalls)
    }

    @Test
    fun `disables previously installed extension when turned off`() {
        val handle = FakeHandle(isEnabled = true, isAllowedInPrivateBrowsing = true)
        val transport = FakeForceDarkTransport(installedHandle = handle)
        val bridge = GeckoForceDarkExtensionBridge(
            runOnMainThread = { it() },
            transport = transport,
        )

        bridge.setEnabled(false)

        assertEquals(0, transport.ensureBuiltInCalls)
        assertEquals(1, transport.disableCalls)
        assertFalse(handle.isEnabled)
    }

    @Test
    fun `enabling installs built-in extension with private browsing and subsequent toggles reuse handle`() {
        val handle = FakeHandle(isEnabled = false, isAllowedInPrivateBrowsing = false)
        val transport = FakeForceDarkTransport(installedHandle = handle)
        val bridge = GeckoForceDarkExtensionBridge(
            runOnMainThread = { it() },
            transport = transport,
        )

        bridge.setEnabled(true)

        assertEquals(1, transport.ensureBuiltInCalls)
        assertEquals(1, transport.allowPrivateCalls)
        assertEquals(1, transport.enableCalls)
        assertTrue(handle.isEnabled)
        assertTrue(handle.isAllowedInPrivateBrowsing)

        bridge.setEnabled(false)
        assertEquals(1, transport.disableCalls)
        assertFalse(handle.isEnabled)

        bridge.setEnabled(true)
        assertEquals(1, transport.ensureBuiltInCalls)
        assertEquals(2, transport.enableCalls)
        assertTrue(handle.isEnabled)
    }

    @Test
    fun `cold start disabled never installed skips extension list lookup`() {
        val transport = FakeForceDarkTransport(installedHandle = null)
        val bridge = GeckoForceDarkExtensionBridge(
            runOnMainThread = { it() },
            transport = transport,
        )
        bridge.applyInitialConfig(forceDarkEnabled = false, forceDarkEverInstalled = false)
        assertEquals(0, transport.findInstalledCalls)
        assertEquals(0, transport.ensureBuiltInCalls)
        assertEquals(0, transport.enableCalls)
        assertEquals(0, transport.disableCalls)
    }

    @Test
    fun `previously installed disabled extension still gets disabled on startup`() {
        val handle = FakeHandle(isEnabled = true, isAllowedInPrivateBrowsing = true)
        val transport = FakeForceDarkTransport(installedHandle = handle)
        val bridge = GeckoForceDarkExtensionBridge(
            runOnMainThread = { it() },
            transport = transport,
        )
        bridge.applyInitialConfig(forceDarkEnabled = false, forceDarkEverInstalled = true)
        assertEquals(1, transport.findInstalledCalls)
        assertEquals(1, transport.disableCalls)
        assertFalse(handle.isEnabled)
    }

    private class FakeHandle(
        override var isEnabled: Boolean,
        override var isAllowedInPrivateBrowsing: Boolean,
    ) : ForceDarkExtensionHandle

    private class FakeForceDarkTransport(
        private val installedHandle: FakeHandle?,
    ) : ForceDarkExtensionTransport {
        var ensureBuiltInCalls = 0
        var findInstalledCalls = 0
        var enableCalls = 0
        var disableCalls = 0
        var allowPrivateCalls = 0

        override fun ensureBuiltIn(onResult: (ForceDarkExtensionHandle?) -> Unit) {
            ensureBuiltInCalls++
            onResult(installedHandle)
        }

        override fun findInstalled(onResult: (ForceDarkExtensionHandle?) -> Unit) {
            findInstalledCalls++
            onResult(installedHandle)
        }

        override fun enable(handle: ForceDarkExtensionHandle) {
            enableCalls++
            (handle as FakeHandle).isEnabled = true
        }

        override fun disable(handle: ForceDarkExtensionHandle) {
            disableCalls++
            (handle as FakeHandle).isEnabled = false
        }

        override fun allowInPrivateBrowsing(handle: ForceDarkExtensionHandle) {
            allowPrivateCalls++
            (handle as FakeHandle).isAllowedInPrivateBrowsing = true
        }
    }
}
