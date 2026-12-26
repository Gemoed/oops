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
package com.common.oops.core.browser.internal.state

import java.util.UUID
import java.util.concurrent.ThreadLocalRandom

/**
 * Generates tab identifiers in canonical RFC-4122 v4 UUID form using [ThreadLocalRandom] so tab
 * creation on the navigation critical path never contends on `SecureRandom`'s shared lock.
 */
internal object TabIdGenerator {
    fun next(): String {
        val random = ThreadLocalRandom.current()
        val mostSignificantBits = (random.nextLong() and -0xF001L) or 0x4000L
        val leastSignificantBits = (random.nextLong() and Long.MAX_VALUE) or Long.MIN_VALUE
        return UUID(mostSignificantBits, leastSignificantBits).toString()
    }
}
