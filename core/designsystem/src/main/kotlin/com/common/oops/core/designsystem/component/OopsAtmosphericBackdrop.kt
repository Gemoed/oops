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
package com.common.oops.core.designsystem.component

import android.graphics.RuntimeShader
import android.os.Build
import android.view.TextureView
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.common.oops.core.designsystem.component.fluid.FluidBackdropController
import com.common.oops.core.designsystem.component.fluid.LocalFluidBackdropController
import com.common.oops.core.designsystem.component.fluid.OopsAtmosphericPalette
import com.common.oops.core.designsystem.theme.OopsTheme
import com.common.oops.core.designsystem.theme.ThemePreviews

private const val ATMOSPHERIC_GRAIN_AGSL = """
float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
half4 main(float2 fragCoord) {
    float2 p1 = floor(fragCoord);
    float2 p2 = floor(fragCoord * 0.5);
    float n = mix(hash12(p1), hash12(p2 + 19.7), 0.42);
    float centered = n - 0.5;
    float shade = centered > 0.0 ? 1.0 : 0.0;
    float a = abs(centered) * 0.14;
    return half4(half3(shade * a), half(a));
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33AtmosphericGrain {
    @DoNotInline
    fun createBrush(): ShaderBrush? = runCatching {
        ShaderBrush(RuntimeShader(ATMOSPHERIC_GRAIN_AGSL))
    }.getOrNull()
}

/**
 * Full-bleed curated dark atmospheric backdrop shared across Oops's No Open Tabs and Tab Switcher
 * surfaces.
 *
 * Always renders the canonical static multi-stop atmospheric [Canvas] as an immediate zero-flash
 * backing and Reduced Motion / hardware fallback. When [fluidController] is provided and fluid
 * rendering is supported, layers a [TextureView]-backed OpenGL ES 3.0 viscous fluid field on top.
 */
@Composable
fun OopsAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    isPrivateTintActive: Boolean = false,
    fluidController: FluidBackdropController? = LocalFluidBackdropController.current,
    isActive: Boolean = true,
) {
    val isInspectionMode = LocalInspectionMode.current
    val renderFluid = !isInspectionMode &&
        isActive &&
        fluidController != null &&
        fluidController.isFluidEnabled
    val grainBrush = remember(isInspectionMode, renderFluid) {
        if (!isInspectionMode && !renderFluid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Api33AtmosphericGrain.createBrush()
        } else {
            null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        StaticOopsAtmosphericCanvas(
            isPrivateTintActive = isPrivateTintActive,
            grainBrush = grainBrush,
            modifier = Modifier.fillMaxSize(),
        )

        var isFluidSurfaceReady by remember(renderFluid) { mutableStateOf(false) }
        LaunchedEffect(renderFluid) {
            if (renderFluid) {
                withFrameNanos { }
                isFluidSurfaceReady = true
            } else {
                isFluidSurfaceReady = false
            }
        }

        if (renderFluid && isFluidSurfaceReady) {
            val activeController = fluidController

            LaunchedEffect(activeController, isPrivateTintActive) {
                activeController.setPrivateTintActive(isPrivateTintActive)
            }

            AndroidView(
                factory = { context ->
                    TextureView(context).also { tv ->
                        activeController.attachTextureView(tv)
                    }
                },
                update = { },
                onRelease = { tv ->
                    activeController.detachTextureView(tv)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun StaticOopsAtmosphericCanvas(
    isPrivateTintActive: Boolean,
    grainBrush: ShaderBrush?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawWithCache {
            val width = size.width
            val height = size.height
            if (width <= 0f || height <= 0f) {
                onDrawBehind {}
            } else {
                val baseBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to OopsAtmosphericPalette.DeepMidnightIndigo,
                        0.34f to OopsAtmosphericPalette.LowerMidIndigo,
                        0.58f to OopsAtmosphericPalette.MidTwilightViolet,
                        0.82f to OopsAtmosphericPalette.UpperSlateIndigo,
                        1.00f to OopsAtmosphericPalette.LowerSlateBlue,
                    ),
                    start = Offset(width * 0.15f, 0f),
                    end = Offset(width * 0.85f, height),
                )
                val upperLeftBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to OopsAtmosphericPalette.UpperLeftIndigoAnchor.copy(alpha = 0.88f),
                        0.48f to OopsAtmosphericPalette.DeepMidnightIndigo.copy(alpha = 0.42f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(width * 0.08f, height * 0.07f),
                    radius = maxOf(width * 0.92f, height * 0.52f),
                )
                val upperRightBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to OopsAtmosphericPalette.UpperRightWarmBurgundy.copy(alpha = 0.78f),
                        0.34f to OopsAtmosphericPalette.UpperRightPlumCore.copy(alpha = 0.42f),
                        0.72f to OopsAtmosphericPalette.UpperRightWarmBurgundy.copy(alpha = 0.14f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(width * 0.94f, height * 0.16f),
                    radius = maxOf(width * 1.15f, height * 0.68f),
                )
                val frostedCenterBrush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to OopsAtmosphericPalette.FrostedVeilTint.copy(alpha = 0.12f),
                        0.55f to OopsAtmosphericPalette.FrostedVeilTint.copy(alpha = 0.07f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(width * 0.48f, height * 0.62f),
                    radius = maxOf(width, height) * 0.78f,
                )
                val frostedVerticalBrush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to OopsAtmosphericPalette.FrostedVeilTint.copy(alpha = 0.09f),
                        0.48f to OopsAtmosphericPalette.FrostedVeilTint.copy(alpha = 0.07f),
                        0.82f to OopsAtmosphericPalette.FrostedVeilTint.copy(alpha = 0.10f),
                        1.00f to OopsAtmosphericPalette.FrostedVeilTint.copy(alpha = 0.06f),
                    ),
                )
                val privateTintColor = OopsAtmosphericPalette.PrivateModeTint.copy(
                    alpha = OopsAtmosphericPalette.PRIVATE_TINT_ALPHA,
                )

                onDrawBehind {
                    drawRect(brush = baseBrush)
                    drawRect(brush = upperLeftBrush)
                    drawRect(brush = upperRightBrush)
                    drawRect(brush = frostedCenterBrush)
                    drawRect(brush = frostedVerticalBrush)
                    if (isPrivateTintActive) {
                        drawRect(color = privateTintColor)
                    }
                    if (grainBrush != null) {
                        drawRect(brush = grainBrush)
                    }
                }
            }
        },
    )
}

@ThemePreviews
@Composable
private fun OopsAtmosphericBackdropPreview() {
    OopsTheme {
        Box(modifier = Modifier.size(width = 200.dp, height = 380.dp)) {
            OopsAtmosphericBackdrop()
        }
    }
}

@ThemePreviews
@Composable
private fun OopsAtmosphericBackdropPrivatePreview() {
    OopsTheme {
        Box(modifier = Modifier.size(width = 200.dp, height = 380.dp)) {
            OopsAtmosphericBackdrop(isPrivateTintActive = true)
        }
    }
}
