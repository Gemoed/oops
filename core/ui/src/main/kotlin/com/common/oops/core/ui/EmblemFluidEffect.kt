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
package com.common.oops.core.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.common.oops.core.designsystem.component.fluid.FLUID_MAX_BUOYANCY_OFFSET_X_DP
import com.common.oops.core.designsystem.component.fluid.FLUID_MAX_BUOYANCY_OFFSET_Y_DP
import com.common.oops.core.designsystem.component.fluid.FLUID_MAX_BUOYANCY_ROTATION_DEG
import com.common.oops.core.designsystem.component.fluid.FluidBackdropController
import com.common.oops.core.designsystem.component.fluid.FluidBuoyancyState
import android.graphics.RenderEffect as AndroidRenderEffect

private const val EMBLEM_LIQUID_REFRACTION_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float2 uFlow;
uniform float uDisturbance;
uniform float uTime;

half4 main(float2 fragCoord) {
    float2 safeRes = max(uResolution, float2(1.0));
    float2 uv = fragCoord / safeRes;
    float waveA = sin(uv.x * 7.5 + uv.y * 5.0 - uTime * 2.1);
    float waveB = cos(uv.y * 8.5 - uv.x * 4.5 + uTime * 1.7);
    float amp = clamp(uDisturbance, 0.0, 1.0) * 3.8;
    float2 offset = (uFlow * 1.8 + float2(waveA, waveB) * 0.65) * amp;
    return content.eval(fragCoord + offset);
}
"""

internal fun emitEmblemMotionImpulse(
    fluidController: FluidBackdropController?,
    offsetX: Float,
    offsetY: Float,
    deltaX: Float,
    deltaY: Float,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    powerScale: Float = 1.0f,
) {
    if (fluidController == null || viewportWidthPx <= 0f || viewportHeightPx <= 0f) return
    fluidController.emitImpulse(
        centerX = viewportWidthPx * 0.5f + offsetX,
        centerY = viewportHeightPx * 0.5f + offsetY,
        deltaX = deltaX,
        deltaY = deltaY,
        viewportWidthPx = viewportWidthPx,
        viewportHeightPx = viewportHeightPx,
        radiusScale = 1.15f,
        powerScale = powerScale,
    )
}

internal fun emitEmblemTwistImpulse(
    fluidController: FluidBackdropController?,
    offsetX: Float,
    offsetY: Float,
    rotationDeltaDeg: Float,
    emblemSizePx: Float,
    scale: Float,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
) {
    if (fluidController == null || viewportWidthPx <= 0f || viewportHeightPx <= 0f) return
    fluidController.emitSwirlImpulse(
        centerX = viewportWidthPx * 0.5f + offsetX,
        centerY = viewportHeightPx * 0.5f + offsetY,
        rotationDeltaDeg = rotationDeltaDeg,
        emblemRadiusPx = emblemSizePx * scale * 0.45f,
        viewportWidthPx = viewportWidthPx,
        viewportHeightPx = viewportHeightPx,
    )
}

/**
 * Pure helper computing bounded buoyancy translation & tilt offsets in dp/degrees for unit testing
 * and Phase-3 `graphicsLayer` evaluation.
 */
internal data class EmblemBuoyancySample(
    val offsetXDp: Float,
    val offsetYDp: Float,
    val rotationDeg: Float,
    val disturbance: Float,
)

internal fun resolveEmblemBuoyancySample(
    buoyancyState: FluidBuoyancyState?,
    reducedMotion: Boolean,
): EmblemBuoyancySample {
    if (reducedMotion || buoyancyState == null) {
        return EmblemBuoyancySample(
            offsetXDp = 0f,
            offsetYDp = 0f,
            rotationDeg = 0f,
            disturbance = 0f,
        )
    }
    return EmblemBuoyancySample(
        offsetXDp = buoyancyState.offsetXDp.coerceIn(-FLUID_MAX_BUOYANCY_OFFSET_X_DP, FLUID_MAX_BUOYANCY_OFFSET_X_DP),
        offsetYDp = buoyancyState.offsetYDp.coerceIn(-FLUID_MAX_BUOYANCY_OFFSET_Y_DP, FLUID_MAX_BUOYANCY_OFFSET_Y_DP),
        rotationDeg = buoyancyState.rotationDeg.coerceIn(-FLUID_MAX_BUOYANCY_ROTATION_DEG, FLUID_MAX_BUOYANCY_ROTATION_DEG),
        disturbance = buoyancyState.disturbance.coerceIn(0f, 1f),
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33EmblemRefraction {
    @DoNotInline
    fun createShader(): Any? = runCatching {
        RuntimeShader(EMBLEM_LIQUID_REFRACTION_AGSL)
    }.getOrNull()

    @DoNotInline
    fun applyEffect(
        scope: GraphicsLayerScope,
        shader: Any,
        width: Float,
        height: Float,
        flowX: Float,
        flowY: Float,
        disturbance: Float,
        elapsedSec: Float,
    ) {
        val runtimeShader = shader as RuntimeShader
        runtimeShader.setFloatUniform("uResolution", width, height)
        runtimeShader.setFloatUniform("uFlow", flowX, flowY)
        runtimeShader.setFloatUniform("uDisturbance", disturbance)
        runtimeShader.setFloatUniform("uTime", elapsedSec)
        scope.renderEffect = AndroidRenderEffect
            .createRuntimeShaderEffect(runtimeShader, "content")
            .asComposeRenderEffect()
    }
}

/**
 * Holds a compiled API 33+ AGSL [RuntimeShader] for optical liquid-glass refraction on
 * `InteractiveOopsEmblem` only, falling back to no-op on API 24-32, previews, or Reduced Motion.
 */
@Stable
internal class EmblemFluidEffectHolder(
    private val refractionShader: Any?,
) {
    fun applyToGraphicsLayer(
        scope: GraphicsLayerScope,
        baseTranslationX: Float,
        baseTranslationY: Float,
        baseRotationZ: Float,
        buoyancyState: FluidBuoyancyState?,
        reducedMotion: Boolean,
    ) {
        // Allocation-free hot path: called from Modifier.graphicsLayer on every frame.
        val activeBuoyancy = if (!reducedMotion) buoyancyState else null
        val offsetXDp = activeBuoyancy?.offsetXDp
            ?.coerceIn(-FLUID_MAX_BUOYANCY_OFFSET_X_DP, FLUID_MAX_BUOYANCY_OFFSET_X_DP) ?: 0f
        val offsetYDp = activeBuoyancy?.offsetYDp
            ?.coerceIn(-FLUID_MAX_BUOYANCY_OFFSET_Y_DP, FLUID_MAX_BUOYANCY_OFFSET_Y_DP) ?: 0f
        val rotationDeg = activeBuoyancy?.rotationDeg
            ?.coerceIn(-FLUID_MAX_BUOYANCY_ROTATION_DEG, FLUID_MAX_BUOYANCY_ROTATION_DEG) ?: 0f
        val disturbance = activeBuoyancy?.disturbance?.coerceIn(0f, 1f) ?: 0f
        with(scope) {
            translationX = baseTranslationX + offsetXDp.dp.toPx()
            translationY = baseTranslationY + offsetYDp.dp.toPx()
            rotationZ = baseRotationZ + rotationDeg

            val shader = refractionShader
            if (shader != null &&
                activeBuoyancy != null &&
                disturbance > 0.005f &&
                size.width > 0f &&
                size.height > 0f &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ) {
                Api33EmblemRefraction.applyEffect(
                    scope = this,
                    shader = shader,
                    width = size.width,
                    height = size.height,
                    flowX = activeBuoyancy.flowX,
                    flowY = activeBuoyancy.flowY,
                    disturbance = disturbance,
                    elapsedSec = activeBuoyancy.elapsedSec,
                )
            } else {
                renderEffect = null
            }
        }
    }
}

@Composable
internal fun rememberEmblemFluidEffectHolder(
    fluidController: FluidBackdropController?,
    reducedMotion: Boolean,
): EmblemFluidEffectHolder {
    val isInspectionMode = LocalInspectionMode.current
    val shader = remember(fluidController, reducedMotion, isInspectionMode) {
        if (!isInspectionMode &&
            !reducedMotion &&
            fluidController != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            Api33EmblemRefraction.createShader()
        } else {
            null
        }
    }
    return remember(shader) { EmblemFluidEffectHolder(shader) }
}
