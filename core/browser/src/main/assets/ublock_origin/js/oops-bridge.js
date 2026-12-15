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
/* global browser */

import µb from './background.js';

const NATIVE_PORT_NAME = 'oopsUblockBridge';
const MAX_RECONNECT_ATTEMPTS = 10;
const RECONNECT_DELAY_MS = 250;

let activePort = null;
let latestPolicy = null;
let reconnectAttempts = 0;
let reconnectTimer = null;

function normalizeHosts(hosts) {
    if (!Array.isArray(hosts)) {
        return [];
    }
    const result = [];
    const seen = new Set();
    for (const entry of hosts) {
        if (typeof entry !== 'string') {
            continue;
        }
        const host = entry.trim().toLowerCase();
        if (host.length > 0 && !seen.has(host)) {
            seen.add(host);
            result.push(host);
        }
    }
    return result;
}

function escapeRegExp(value) {
    return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function buildTrustedSiteLines(policy) {
    const baseDirectives = Array.isArray(µb.defaultTrustedSiteDirectives)
        ? µb.defaultTrustedSiteDirectives
        : ['chrome-extension-scheme', 'moz-extension-scheme'];
    const lines = [...baseDirectives];
    if (policy.globalEnabled !== false) {
        for (const host of normalizeHosts(policy.allowlistedHosts)) {
            lines.push(host);
        }
        return lines;
    }
    const enabledHosts = normalizeHosts(policy.enabledOverrideHosts);
    if (enabledHosts.length === 0) {
        lines.push('/^https?:\\/\\//');
    } else {
        const hostPattern = enabledHosts.map(escapeRegExp).join('|');
        lines.push(`/^https?:\\/\\/(?!(?:[^/]+\\.)?(?:${hostPattern})(?::\\d+)?(?:\\/|\\?|#|$))/`);
    }
    return lines;
}

async function applyPolicy(policy) {
    try {
        await µb.isReadyPromise;
    } catch (_) {
        // Proceed with trustedSites update even if optional startup step threw.
    }
    const lines = buildTrustedSiteLines(policy);
    µb.trustedSites.fromLines(lines);
    if (typeof µb.saveWhitelist === 'function') {
        µb.saveWhitelist();
    }
}

function scheduleReconnect() {
    if (reconnectTimer !== null || reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
        return;
    }
    reconnectAttempts += 1;
    reconnectTimer = setTimeout(() => {
        reconnectTimer = null;
        connectBridge();
    }, RECONNECT_DELAY_MS);
}

function connectBridge() {
    if (activePort !== null) {
        return;
    }
    let port;
    try {
        port = browser.runtime.connectNative(NATIVE_PORT_NAME);
    } catch (_) {
        scheduleReconnect();
        return;
    }
    activePort = port;
    port.onMessage.addListener(message => {
        if (!message || typeof message !== 'object') {
            return;
        }
        reconnectAttempts = 0;
        latestPolicy = message;
        void applyPolicy(message);
    });
    port.onDisconnect.addListener(() => {
        if (activePort === port) {
            activePort = null;
        }
        if (latestPolicy === null) {
            scheduleReconnect();
        }
    });
}

connectBridge();
