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
package com.common.oops.core.domain.port

/**
 * Domain-layer alias for the typed privacy-safe telemetry recorder port.
 *
 * The interface lives in `:core:model` so `:core:data` and `:core:browser` can implement and
 * inject it without a `:core:domain <-> :core:data` module cycle. Feature modules import this
 * domain port path.
 */
typealias TelemetryRecorder = com.common.oops.core.model.telemetry.TelemetryRecorder

/** Default no-op recorder for previews and tests. */
val NoOpTelemetryRecorder: TelemetryRecorder = com.common.oops.core.model.telemetry.NoOpTelemetryRecorder
