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
package com.common.oops.core.designsystem.component.fluid

import android.opengl.GLES30
import android.os.Build
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val SIM_LONG_AXIS = 176
private const val SIM_SHORT_AXIS_MIN = 88
private const val PRESSURE_JACOBI_PASSES = 12
private const val CALM_PRESSURE_JACOBI_PASSES = 8
private const val ACTIVE_IMPULSE_HOLD_FRAMES = 90
private const val VELOCITY_IMPULSE_GAIN = 14.0f
private const val DISTURBANCE_IMPULSE_GAIN = 10.5f

/**
 * Owns compiled GLSL programs and offscreen `RGBA16F` ping-pong targets for the multi-pass 2D
 * Eulerian fluid simulation (`SPLAT`, `CURL`, `VORTICITY`, `DIVERGENCE`, 12x `PRESSURE`,
 * `PROJECT`, `ADVECT`, `DISPLAY`). Must be called strictly on the GL thread.
 */
internal class FluidGlSimulationPipeline(
    private val config: FluidBackdropConfig,
    private val impulseBuffer: FluidImpulseRingBuffer,
) {
    private val scratchX = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    private val scratchY = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    private val scratchDx = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    private val scratchDy = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    private val scratchRadius = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    private val scratchPower = FloatArray(FLUID_IMPULSE_BUFFER_CAPACITY)
    private val scratchIsSwirl = BooleanArray(FLUID_IMPULSE_BUFFER_CAPACITY)

    private var splatProg: GlProgramHandle? = null
    private var advectProg: GlProgramHandle? = null
    private var colorAdvectProg: GlProgramHandle? = null
    private var curlProg: GlProgramHandle? = null
    private var vorticityProg: GlProgramHandle? = null
    private var divergenceProg: GlProgramHandle? = null
    private var pressureProg: GlProgramHandle? = null
    private var projectProg: GlProgramHandle? = null
    private var displayProg: GlProgramHandle? = null

    // Cached uniform locations avoid per-frame String hashing/boxing in the GL render loop.
    private var splatUTarget = 0
    private var splatUPoint = 0
    private var splatUValue = 0
    private var splatURadius = 0
    private var splatURatio = 0
    private var splatUSwirlMode = 0
    private var advectUVelocity = 0
    private var advectUSource = 0
    private var advectUDt = 0
    private var advectUDissipation = 0
    private var colorUvelocity = 0
    private var colorUDisturbance = 0
    private var colorUcolor = 0
    private var colorUTexel = 0
    private var colorUresolution = 0
    private var colorUDt = 0
    private var colorUadvectScale = 0
    private var colorUrelaxCalm = 0
    private var colorUrelaxActive = 0
    private var curlUvelocity = 0
    private var curlUTexel = 0
    private var vorticityUvelocity = 0
    private var vorticityUCurl = 0
    private var vorticityUTexel = 0
    private var vorticityUCurlStrength = 0
    private var vorticityUDt = 0
    private var divergenceUvelocity = 0
    private var divergenceUTexel = 0
    private var pressureUDivergence = 0
    private var pressureUTexel = 0
    private var pressureUPressure = 0
    private var projectUPressure = 0
    private var projectUvelocity = 0
    private var projectUTexel = 0
    private var displayUvelocity = 0
    private var displayUDisturbance = 0
    private var displayUcolor = 0
    private var displayUTexel = 0
    private var displayUresolution = 0
    private var displayUdistortion = 0
    private var displayUsoftness = 0
    private var displayUgloss = 0
    private var displayUprivateAlpha = 0
    private var displayUgrainEnabled = 0

    private var velocity: GlPingPongTarget? = null
    private var disturbance: GlPingPongTarget? = null
    private var color: GlPingPongTarget? = null
    private var pressure: GlPingPongTarget? = null
    private var divergence: GlFboTarget? = null
    private var curl: GlFboTarget? = null

    private var simWidth = 0
    private var simHeight = 0
    private var colorSeeded = false
    private var idlePhaseRad = 0f
    private var targetPrivateAlpha = 0f
    private var currentPrivateAlpha = 0f
    private var activeImpulseFramesRemaining = ACTIVE_IMPULSE_HOLD_FRAMES

    fun compilePrograms(): Boolean {
        val splat = buildGlProgram(FluidGlPrograms.SPLAT_FRAGMENT_SHADER) ?: return false
        val advect = buildGlProgram(FluidGlPrograms.ADVECT_FRAGMENT_SHADER) ?: return false
        val color = buildGlProgram(FluidGlPrograms.COLOR_ADVECT_FRAGMENT_SHADER) ?: return false
        val curl = buildGlProgram(FluidGlPrograms.CURL_FRAGMENT_SHADER) ?: return false
        val vorticity = buildGlProgram(FluidGlPrograms.VORTICITY_FRAGMENT_SHADER) ?: return false
        val divergence = buildGlProgram(FluidGlPrograms.DIVERGENCE_FRAGMENT_SHADER) ?: return false
        val pressure = buildGlProgram(FluidGlPrograms.PRESSURE_FRAGMENT_SHADER) ?: return false
        val project = buildGlProgram(FluidGlPrograms.PROJECT_FRAGMENT_SHADER) ?: return false
        val display = buildGlProgram(FluidGlPrograms.DISPLAY_FRAGMENT_SHADER) ?: return false
        splatProg = splat
        advectProg = advect
        colorAdvectProg = color
        curlProg = curl
        vorticityProg = vorticity
        divergenceProg = divergence
        pressureProg = pressure
        projectProg = project
        displayProg = display

        splatUTarget = splat.uniform("u_target")
        splatUPoint = splat.uniform("u_point")
        splatUValue = splat.uniform("u_value")
        splatURadius = splat.uniform("u_radius")
        splatURatio = splat.uniform("u_ratio")
        splatUSwirlMode = splat.uniform("u_swirl_mode")

        advectUVelocity = advect.uniform("u_velocity")
        advectUSource = advect.uniform("u_source")
        advectUDt = advect.uniform("u_dt")
        advectUDissipation = advect.uniform("u_dissipation")

        colorUvelocity = color.uniform("u_velocity")
        colorUDisturbance = color.uniform("u_disturbance")
        colorUcolor = color.uniform("u_color")
        colorUTexel = color.uniform("u_texel")
        colorUresolution = color.uniform("u_resolution")
        colorUDt = color.uniform("u_dt")
        colorUadvectScale = color.uniform("u_advect_scale")
        colorUrelaxCalm = color.uniform("u_relax_calm")
        colorUrelaxActive = color.uniform("u_relax_active")

        curlUvelocity = curl.uniform("u_velocity")
        curlUTexel = curl.uniform("u_texel")

        vorticityUvelocity = vorticity.uniform("u_velocity")
        vorticityUCurl = vorticity.uniform("u_curl")
        vorticityUTexel = vorticity.uniform("u_texel")
        vorticityUCurlStrength = vorticity.uniform("u_curl_strength")
        vorticityUDt = vorticity.uniform("u_dt")

        divergenceUvelocity = divergence.uniform("u_velocity")
        divergenceUTexel = divergence.uniform("u_texel")

        pressureUDivergence = pressure.uniform("u_divergence")
        pressureUTexel = pressure.uniform("u_texel")
        pressureUPressure = pressure.uniform("u_pressure")

        projectUPressure = project.uniform("u_pressure")
        projectUvelocity = project.uniform("u_velocity")
        projectUTexel = project.uniform("u_texel")

        displayUvelocity = display.uniform("u_velocity")
        displayUDisturbance = display.uniform("u_disturbance")
        displayUcolor = display.uniform("u_color")
        displayUTexel = display.uniform("u_texel")
        displayUresolution = display.uniform("u_resolution")
        displayUdistortion = display.uniform("u_distortion")
        displayUsoftness = display.uniform("u_softness")
        displayUgloss = display.uniform("u_gloss")
        displayUprivateAlpha = display.uniform("u_private_alpha")
        displayUgrainEnabled = display.uniform("u_grain_enabled")
        return true
    }

    fun ensureTargets(viewportWidth: Int, viewportHeight: Int): Boolean {
        val aspect = (viewportWidth.toFloat() / viewportHeight.coerceAtLeast(1).toFloat()).coerceIn(0.35f, 2.85f)
        val targetW: Int
        val targetH: Int
        if (viewportWidth >= viewportHeight) {
            targetW = SIM_LONG_AXIS
            targetH = (SIM_LONG_AXIS / aspect).roundToInt().coerceIn(SIM_SHORT_AXIS_MIN, SIM_LONG_AXIS)
        } else {
            targetH = SIM_LONG_AXIS
            targetW = (SIM_LONG_AXIS * aspect).roundToInt().coerceIn(SIM_SHORT_AXIS_MIN, SIM_LONG_AXIS)
        }
        if (velocity != null && simWidth == targetW && simHeight == targetH) return true

        disposeTargets()
        simWidth = targetW
        simHeight = targetH
        colorSeeded = false

        val vel = createPingPongTarget(targetW, targetH)
        val dist = createPingPongTarget(targetW, targetH)
        val col = createPingPongTarget(targetW, targetH)
        val press = createPingPongTarget(targetW, targetH)
        val div = createFboTarget(targetW, targetH)
        val crl = createFboTarget(targetW, targetH)
        if (vel == null || dist == null || col == null || press == null || div == null || crl == null) {
            vel?.dispose()
            dist?.dispose()
            col?.dispose()
            press?.dispose()
            div?.dispose()
            crl?.dispose()
            return false
        }
        velocity = vel
        disturbance = dist
        color = col
        pressure = press
        divergence = div
        curl = crl
        return true
    }

    fun setPrivateTintTarget(active: Boolean, snapCurrent: Boolean) {
        targetPrivateAlpha = if (active) 1f else 0f
        if (snapCurrent) {
            currentPrivateAlpha = targetPrivateAlpha
        }
    }

    fun stepSimulation(dt: Float, viewportWidth: Int, viewportHeight: Int, quadVao: Int) {
        val vel = velocity ?: return
        val dist = disturbance ?: return
        val press = pressure ?: return
        val div = divergence ?: return
        val crl = curl ?: return

        val ratio = viewportWidth.toFloat() / viewportHeight.coerceAtLeast(1).toFloat()
        val texelX = 1f / simWidth.coerceAtLeast(1)
        val texelY = 1f / simHeight.coerceAtLeast(1)

        GLES30.glBindVertexArray(quadVao)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glViewport(0, 0, simWidth, simHeight)

        val count = impulseBuffer.drainInto(
            outX = scratchX,
            outY = scratchY,
            outDx = scratchDx,
            outDy = scratchDy,
            outRadiusScale = scratchRadius,
            outPowerScale = scratchPower,
            outIsSwirl = scratchIsSwirl,
        )
        for (i in 0 until count) {
            applyImpulse(vel, dist, scratchX[i], scratchY[i], scratchDx[i], scratchDy[i], scratchRadius[i], scratchPower[i], scratchIsSwirl[i], ratio)
        }
        if (count > 0 || kotlin.math.abs(targetPrivateAlpha - currentPrivateAlpha) > 0.001f) {
            activeImpulseFramesRemaining = ACTIVE_IMPULSE_HOLD_FRAMES
        } else if (activeImpulseFramesRemaining > 0) {
            activeImpulseFramesRemaining--
        }
        val jacobiPasses = if (activeImpulseFramesRemaining > 0) {
            PRESSURE_JACOBI_PASSES
        } else {
            CALM_PRESSURE_JACOBI_PASSES
        }

        if (config.idleSpeed > 0f) {
            idlePhaseRad = (idlePhaseRad + dt * config.idleSpeed) % (2.0 * Math.PI * 100.0).toFloat()
            val ix = 0.5f + 0.17f * sin(idlePhaseRad)
            val iy = 0.5f + 0.14f * sin(2f * idlePhaseRad)
            val idVx = 0.17f * config.idleSpeed * cos(idlePhaseRad) * dt
            val idVy = 0.28f * config.idleSpeed * cos(2f * idlePhaseRad) * dt
            splatPass(
                vel = vel,
                dist = dist,
                px = ix,
                py = iy,
                vx = idVx * VELOCITY_IMPULSE_GAIN * 0.55f,
                vy = idVy * VELOCITY_IMPULSE_GAIN * 0.55f,
                distMag = config.cursorPower * config.idlePowerScale * dt * 14f,
                radius = config.cursorSize * 1.65f,
                ratio = ratio,
                swirlMode = false,
            )
        }

        ensureColorSeeded(viewportWidth, viewportHeight, quadVao)
        runFluidSolvers(vel, dist, press, div, crl, dt, texelX, texelY, jacobiPasses)
        stepColorAdvection(vel, dist, dt, texelX, texelY, viewportWidth, viewportHeight)
        currentPrivateAlpha += (targetPrivateAlpha - currentPrivateAlpha) * (dt * 7f).coerceIn(0f, 1f)
        drawDisplay(viewportWidth, viewportHeight, quadVao)
    }

    fun drawDisplay(viewportWidth: Int, viewportHeight: Int, quadVao: Int) {
        val vel = velocity ?: return
        val dist = disturbance ?: return
        val col = color ?: return
        val disp = displayProg ?: return
        ensureColorSeeded(viewportWidth, viewportHeight, quadVao)
        GLES30.glBindVertexArray(quadVao)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
        GLES30.glUseProgram(disp.id)
        bindTexture(0, vel.read.textureId)
        bindTexture(1, dist.read.textureId)
        bindTexture(2, col.read.textureId)
        GLES30.glUniform1i(displayUvelocity, 0)
        GLES30.glUniform1i(displayUDisturbance, 1)
        GLES30.glUniform1i(displayUcolor, 2)
        GLES30.glUniform2f(displayUTexel, 1f / simWidth.coerceAtLeast(1), 1f / simHeight.coerceAtLeast(1))
        GLES30.glUniform2f(displayUresolution, viewportWidth.toFloat(), viewportHeight.toFloat())
        GLES30.glUniform1f(displayUdistortion, config.distortion)
        GLES30.glUniform1f(displayUsoftness, config.softness)
        GLES30.glUniform1f(displayUgloss, config.gloss)
        GLES30.glUniform1f(displayUprivateAlpha, currentPrivateAlpha)
        GLES30.glUniform1f(
            displayUgrainEnabled,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 1f else 0f,
        )
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
    }

    fun disposeAll() {
        disposeTargets()
        splatProg?.dispose()
        splatProg = null
        advectProg?.dispose()
        advectProg = null
        colorAdvectProg?.dispose()
        colorAdvectProg = null
        curlProg?.dispose()
        curlProg = null
        vorticityProg?.dispose()
        vorticityProg = null
        divergenceProg?.dispose()
        divergenceProg = null
        pressureProg?.dispose()
        pressureProg = null
        projectProg?.dispose()
        projectProg = null
        displayProg?.dispose()
        displayProg = null
    }

    private fun disposeTargets() {
        colorSeeded = false
        velocity?.dispose()
        velocity = null
        disturbance?.dispose()
        disturbance = null
        color?.dispose()
        color = null
        pressure?.dispose()
        pressure = null
        divergence?.dispose()
        divergence = null
        curl?.dispose()
        curl = null
    }

    private fun ensureColorSeeded(viewportWidth: Int, viewportHeight: Int, quadVao: Int) {
        if (colorSeeded) return
        val vel = velocity ?: return
        val dist = disturbance ?: return
        val col = color ?: return
        val prog = colorAdvectProg ?: return

        GLES30.glBindVertexArray(quadVao)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glViewport(0, 0, simWidth, simHeight)
        GLES30.glUseProgram(prog.id)
        bindTexture(0, vel.read.textureId)
        bindTexture(1, dist.read.textureId)
        bindTexture(2, col.read.textureId)
        GLES30.glUniform1i(colorUvelocity, 0)
        GLES30.glUniform1i(colorUDisturbance, 1)
        GLES30.glUniform1i(colorUcolor, 2)
        GLES30.glUniform2f(colorUTexel, 1f / simWidth.coerceAtLeast(1), 1f / simHeight.coerceAtLeast(1))
        GLES30.glUniform2f(colorUresolution, viewportWidth.toFloat(), viewportHeight.toFloat())
        GLES30.glUniform1f(colorUDt, 0f)
        GLES30.glUniform1f(colorUadvectScale, 0f)
        GLES30.glUniform1f(colorUrelaxCalm, 1f)
        GLES30.glUniform1f(colorUrelaxActive, 1f)
        drawToFbo(col.write.fboId)
        col.swap()
        colorSeeded = true
    }

    private fun stepColorAdvection(
        vel: GlPingPongTarget,
        dist: GlPingPongTarget,
        dt: Float,
        texelX: Float,
        texelY: Float,
        viewportWidth: Int,
        viewportHeight: Int,
    ) {
        val col = color ?: return
        val prog = colorAdvectProg ?: return
        val dtFrames = (dt * 60f).toDouble()
        val relaxCalm = (1.0 - 0.976.pow(dtFrames)).toFloat()
        val relaxActive = (1.0 - 0.994.pow(dtFrames)).toFloat()

        GLES30.glUseProgram(prog.id)
        bindTexture(0, vel.read.textureId)
        bindTexture(1, dist.read.textureId)
        bindTexture(2, col.read.textureId)
        GLES30.glUniform1i(colorUvelocity, 0)
        GLES30.glUniform1i(colorUDisturbance, 1)
        GLES30.glUniform1i(colorUcolor, 2)
        GLES30.glUniform2f(colorUTexel, texelX, texelY)
        GLES30.glUniform2f(colorUresolution, viewportWidth.toFloat(), viewportHeight.toFloat())
        GLES30.glUniform1f(colorUDt, dt)
        GLES30.glUniform1f(colorUadvectScale, 1.85f)
        GLES30.glUniform1f(colorUrelaxCalm, relaxCalm)
        GLES30.glUniform1f(colorUrelaxActive, relaxActive)
        drawToFbo(col.write.fboId)
        col.swap()
    }

    private fun runFluidSolvers(
        vel: GlPingPongTarget,
        dist: GlPingPongTarget,
        press: GlPingPongTarget,
        div: GlFboTarget,
        crl: GlFboTarget,
        dt: Float,
        texelX: Float,
        texelY: Float,
        jacobiPasses: Int,
    ) {
        val cProg = curlProg!!
        GLES30.glUseProgram(cProg.id)
        bindTexture(0, vel.read.textureId)
        GLES30.glUniform1i(curlUvelocity, 0)
        GLES30.glUniform2f(curlUTexel, texelX, texelY)
        drawToFbo(crl.fboId)

        val vProg = vorticityProg!!
        GLES30.glUseProgram(vProg.id)
        bindTexture(0, vel.read.textureId)
        bindTexture(1, crl.textureId)
        GLES30.glUniform1i(vorticityUvelocity, 0)
        GLES30.glUniform1i(vorticityUCurl, 1)
        GLES30.glUniform2f(vorticityUTexel, texelX, texelY)
        GLES30.glUniform1f(vorticityUCurlStrength, config.swirl * 18f)
        GLES30.glUniform1f(vorticityUDt, dt)
        drawToFbo(vel.write.fboId)
        vel.swap()

        val dProg = divergenceProg!!
        GLES30.glUseProgram(dProg.id)
        bindTexture(0, vel.read.textureId)
        GLES30.glUniform1i(divergenceUvelocity, 0)
        GLES30.glUniform2f(divergenceUTexel, texelX, texelY)
        drawToFbo(div.fboId)

        val pProg = pressureProg!!
        GLES30.glUseProgram(pProg.id)
        bindTexture(1, div.textureId)
        GLES30.glUniform1i(pressureUDivergence, 1)
        GLES30.glUniform2f(pressureUTexel, texelX, texelY)
        for (pass in 0 until jacobiPasses) {
            bindTexture(0, press.read.textureId)
            GLES30.glUniform1i(pressureUPressure, 0)
            drawToFbo(press.write.fboId)
            press.swap()
        }

        val projProg = projectProg!!
        GLES30.glUseProgram(projProg.id)
        bindTexture(0, press.read.textureId)
        bindTexture(1, vel.read.textureId)
        GLES30.glUniform1i(projectUPressure, 0)
        GLES30.glUniform1i(projectUvelocity, 1)
        GLES30.glUniform2f(projectUTexel, texelX, texelY)
        drawToFbo(vel.write.fboId)
        vel.swap()

        val normalizedVelDecay = config.dissipationVel.toDouble().pow((dt * 60f).toDouble()).toFloat()
        val normalizedDistDecay = config.dissipationDist.toDouble().pow((dt * 60f).toDouble()).toFloat()

        val aProg = advectProg!!
        GLES30.glUseProgram(aProg.id)
        bindTexture(0, vel.read.textureId)
        bindTexture(1, vel.read.textureId)
        GLES30.glUniform1i(advectUVelocity, 0)
        GLES30.glUniform1i(advectUSource, 1)
        GLES30.glUniform1f(advectUDt, dt)
        GLES30.glUniform1f(advectUDissipation, normalizedVelDecay)
        drawToFbo(vel.write.fboId)
        vel.swap()

        bindTexture(0, vel.read.textureId)
        bindTexture(1, dist.read.textureId)
        GLES30.glUniform1i(advectUVelocity, 0)
        GLES30.glUniform1i(advectUSource, 1)
        GLES30.glUniform1f(advectUDt, dt)
        GLES30.glUniform1f(advectUDissipation, normalizedDistDecay)
        drawToFbo(dist.write.fboId)
        dist.swap()
    }

    private fun applyImpulse(
        vel: GlPingPongTarget,
        dist: GlPingPongTarget,
        nx: Float,
        ny: Float,
        ndx: Float,
        ndy: Float,
        rScale: Float,
        pScale: Float,
        isSwirl: Boolean,
        ratio: Float,
    ) {
        val radius = config.cursorSize * rScale
        if (isSwirl) {
            splatPass(
                vel = vel,
                dist = dist,
                px = nx,
                py = ny,
                vx = ndx * VELOCITY_IMPULSE_GAIN * 0.42f * pScale,
                vy = 0f,
                distMag = config.cursorPower * pScale * 0.65f,
                radius = radius,
                ratio = ratio,
                swirlMode = true,
            )
            return
        }

        val segLen = hypot(ndx, ndy)
        val steps = if (segLen > 0.015f) ceil(segLen / 0.015f).toInt().coerceIn(1, 10) else 1
        val startX = nx - ndx
        val startY = ny - ndy
        val stepVx = (ndx * VELOCITY_IMPULSE_GAIN * pScale) / steps
        val stepVy = (ndy * VELOCITY_IMPULSE_GAIN * pScale) / steps
        val stepDist = (segLen * DISTURBANCE_IMPULSE_GAIN * config.cursorPower * pScale) / steps

        for (s in 1..steps) {
            val t = s.toFloat() / steps.toFloat()
            splatPass(
                vel = vel,
                dist = dist,
                px = (startX + ndx * t).coerceIn(0f, 1f),
                py = (startY + ndy * t).coerceIn(0f, 1f),
                vx = stepVx,
                vy = stepVy,
                distMag = stepDist,
                radius = radius,
                ratio = ratio,
                swirlMode = false,
            )
        }
    }

    private fun splatPass(
        vel: GlPingPongTarget,
        dist: GlPingPongTarget,
        px: Float,
        py: Float,
        vx: Float,
        vy: Float,
        distMag: Float,
        radius: Float,
        ratio: Float,
        swirlMode: Boolean,
    ) {
        val prog = splatProg!!
        GLES30.glUseProgram(prog.id)
        bindTexture(0, vel.read.textureId)
        GLES30.glUniform1i(splatUTarget, 0)
        GLES30.glUniform2f(splatUPoint, px, py)
        GLES30.glUniform3f(splatUValue, vx, vy, 0f)
        GLES30.glUniform1f(splatURadius, radius)
        GLES30.glUniform1f(splatURatio, ratio)
        GLES30.glUniform1f(splatUSwirlMode, if (swirlMode) 1f else 0f)
        drawToFbo(vel.write.fboId)
        vel.swap()

        bindTexture(0, dist.read.textureId)
        GLES30.glUniform1i(splatUTarget, 0)
        GLES30.glUniform2f(splatUPoint, px, py)
        GLES30.glUniform3f(splatUValue, distMag, 0f, 0f)
        GLES30.glUniform1f(splatURadius, radius)
        GLES30.glUniform1f(splatURatio, ratio)
        GLES30.glUniform1f(splatUSwirlMode, 0f)
        drawToFbo(dist.write.fboId)
        dist.swap()
    }

    private fun drawToFbo(fboId: Int) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun bindTexture(unit: Int, textureId: Int) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
    }
}
