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

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Choreographer
import android.view.TextureView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Persistent OpenGL ES 3.0 multi-pass fluid simulation host owned by [FluidBackdropController].
 *
 * Maintains one long-lived [EGLContext] and offscreen `RGBA16F` simulation targets on a dedicated
 * [HandlerThread], swapping only the window [EGLSurface] when `TextureView` instances attach across
 * root navigation transitions so fluid state persists without resets or flashes.
 */
internal class FluidGlRenderer(
    config: FluidBackdropConfig,
    impulseBuffer: FluidImpulseRingBuffer,
    private val onHardwareUnsupported: () -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val glThread = HandlerThread("OopsFluidGL").apply { start() }
    private val glHandler = Handler(glThread.looper)
    private val pipeline = FluidGlSimulationPipeline(config, impulseBuffer)

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglConfig: EGLConfig? = null
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var pbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var windowSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var activeSurfaceTexture: SurfaceTexture? = null
    private var lastSurfaceTexture: SurfaceTexture? = null
    private var lastSurfaceWidth = 0
    private var lastSurfaceHeight = 0
    private var attachedView: TextureView? = null
    private var viewportWidth = 0
    private var viewportHeight = 0
    private var quadVbo = 0
    private var quadVao = 0

    private var choreographer: Choreographer? = null
    private var initialized = false
    private var failed = false
    private var released = false
    private var simulationActive = false
    private var frameScheduled = false
    private var lastFrameNanos = 0L

    private val frameCallback = Choreographer.FrameCallback { frameNanos ->
        frameScheduled = false
        if (released || failed || !simulationActive || windowSurface == EGL14.EGL_NO_SURFACE) {
            return@FrameCallback
        }
        val dt = if (lastFrameNanos == 0L) {
            1f / 60f
        } else {
            ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.004f, 0.033f)
        }
        lastFrameNanos = frameNanos
        if (makeSurfaceCurrent(windowSurface)) {
            pipeline.stepSimulation(dt, viewportWidth, viewportHeight, quadVao)
            EGL14.eglSwapBuffers(eglDisplay, windowSurface)
        }
        scheduleNextFrame()
    }

    private val surfaceListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            postSurfaceAttach(surface, width, height)
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
            postSurfaceResize(surface, width, height)
        }

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            postSurfaceDetach(surface)
            return true
        }

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
    }

    fun attachTextureView(textureView: TextureView) {
        if (released || failed) return
        val previousView = attachedView
        if (previousView != null && previousView !== textureView && previousView.surfaceTextureListener === surfaceListener) {
            previousView.surfaceTextureListener = null
        }
        attachedView = textureView
        textureView.isOpaque = true
        textureView.surfaceTextureListener = surfaceListener
        val existingSurface = textureView.surfaceTexture
        if (textureView.isAvailable && existingSurface != null && textureView.width > 0 && textureView.height > 0) {
            postSurfaceAttach(existingSurface, textureView.width, textureView.height)
        }
    }

    fun detachTextureView(textureView: TextureView) {
        if (attachedView !== textureView) return
        attachedView = null
        if (textureView.surfaceTextureListener === surfaceListener) {
            textureView.surfaceTextureListener = null
        }
        postSurfaceDetach(textureView.surfaceTexture)
    }

    fun setSimulationActive(active: Boolean) {
        glHandler.post {
            if (released || failed) return@post
            simulationActive = active
            if (active) {
                lastFrameNanos = 0L
                val surface = lastSurfaceTexture
                if (!initialized && surface != null && lastSurfaceWidth > 0 && lastSurfaceHeight > 0) {
                    if (!initGlContext()) {
                        markHardwareUnsupported()
                        return@post
                    }
                    bindWindowSurface(surface, lastSurfaceWidth, lastSurfaceHeight)
                    if (!pipeline.ensureTargets(lastSurfaceWidth, lastSurfaceHeight)) {
                        markHardwareUnsupported()
                        return@post
                    }
                }
                if (windowSurface != EGL14.EGL_NO_SURFACE && initialized) {
                    renderDisplayOnly()
                    scheduleNextFrame()
                }
            } else {
                unscheduleFrame()
            }
        }
    }

    fun setPrivateTintActive(active: Boolean) {
        glHandler.post {
            pipeline.setPrivateTintTarget(active = active, snapCurrent = !simulationActive)
            if (!simulationActive && initialized && windowSurface != EGL14.EGL_NO_SURFACE) {
                renderDisplayOnly()
            }
        }
    }

    fun releaseIdleResources() {
        glHandler.post {
            if (released || simulationActive) return@post
            unscheduleFrame()
            tearDownGlResources()
        }
    }

    fun release() {
        attachedView?.let { view ->
            if (view.surfaceTextureListener === surfaceListener) {
                view.surfaceTextureListener = null
            }
        }
        attachedView = null
        glHandler.post {
            if (released) return@post
            released = true
            unscheduleFrame()
            tearDownGlResources()
            glThread.quitSafely()
        }
    }

    private fun postSurfaceAttach(surface: SurfaceTexture, width: Int, height: Int) {
        glHandler.post {
            if (released || failed) return@post
            lastSurfaceTexture = surface
            lastSurfaceWidth = width
            lastSurfaceHeight = height
            if (!initialized && !initGlContext()) {
                markHardwareUnsupported()
                return@post
            }
            if (width <= 0 || height <= 0) return@post
            bindWindowSurface(surface, width, height)
            if (!pipeline.ensureTargets(width, height)) {
                markHardwareUnsupported()
                return@post
            }
            if (windowSurface != EGL14.EGL_NO_SURFACE) {
                renderDisplayOnly()
                if (simulationActive) {
                    lastFrameNanos = 0L
                    scheduleNextFrame()
                }
            }
        }
    }

    private fun postSurfaceResize(surface: SurfaceTexture, width: Int, height: Int) {
        glHandler.post {
            if (released || failed || !initialized) return@post
            if (activeSurfaceTexture !== surface || width <= 0 || height <= 0) return@post
            viewportWidth = width
            viewportHeight = height
            if (!pipeline.ensureTargets(width, height)) {
                markHardwareUnsupported()
                return@post
            }
            if (windowSurface != EGL14.EGL_NO_SURFACE) {
                renderDisplayOnly()
            }
        }
    }

    private fun postSurfaceDetach(surface: SurfaceTexture?) {
        glHandler.post {
            if (released) return@post
            if (surface != null && lastSurfaceTexture === surface) {
                lastSurfaceTexture = null
                lastSurfaceWidth = 0
                lastSurfaceHeight = 0
            }
            if (surface != null && activeSurfaceTexture != null && activeSurfaceTexture !== surface) {
                return@post
            }
            unscheduleFrame()
            destroyWindowSurface()
        }
    }

    private fun scheduleNextFrame() {
        if (!frameScheduled && !released && !failed && simulationActive) {
            frameScheduled = true
            choreographer?.postFrameCallback(frameCallback)
        }
    }

    private fun unscheduleFrame() {
        if (frameScheduled) {
            choreographer?.removeFrameCallback(frameCallback)
            frameScheduled = false
        }
    }

    private fun initGlContext(): Boolean {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return false
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return false

        val configAttribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) ||
            numConfigs[0] <= 0 ||
            configs[0] == null
        ) {
            return false
        }

        val chosenConfig = configs[0]!!
        val context = EGL14.eglCreateContext(
            display,
            chosenConfig,
            EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE),
            0,
        )
        if (context == EGL14.EGL_NO_CONTEXT) return false

        val pbuffer = EGL14.eglCreatePbufferSurface(
            display,
            chosenConfig,
            intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
            0,
        )
        if (pbuffer == EGL14.EGL_NO_SURFACE) {
            EGL14.eglDestroyContext(display, context)
            return false
        }

        if (!EGL14.eglMakeCurrent(display, pbuffer, pbuffer, context) || !supportsRgba16fRenderTarget()) {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, pbuffer)
            EGL14.eglDestroyContext(display, context)
            return false
        }

        eglDisplay = display
        eglConfig = chosenConfig
        eglContext = context
        pbufferSurface = pbuffer
        choreographer = Choreographer.getInstance()

        if (!createQuadGeometry() || !pipeline.compilePrograms()) {
            tearDownGlResources()
            return false
        }

        initialized = true
        return true
    }

    private fun bindWindowSurface(surface: SurfaceTexture, width: Int, height: Int) {
        val cfg = eglConfig ?: return
        if (activeSurfaceTexture === surface && windowSurface != EGL14.EGL_NO_SURFACE) {
            viewportWidth = width
            viewportHeight = height
            makeSurfaceCurrent(windowSurface)
            return
        }
        destroyWindowSurface()
        val created = EGL14.eglCreateWindowSurface(eglDisplay, cfg, surface, intArrayOf(EGL14.EGL_NONE), 0)
        if (created == EGL14.EGL_NO_SURFACE) return
        activeSurfaceTexture = surface
        windowSurface = created
        viewportWidth = width
        viewportHeight = height
        makeSurfaceCurrent(windowSurface)
    }

    private fun destroyWindowSurface() {
        activeSurfaceTexture = null
        if (windowSurface != EGL14.EGL_NO_SURFACE) {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && pbufferSurface != EGL14.EGL_NO_SURFACE && eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglMakeCurrent(eglDisplay, pbufferSurface, pbufferSurface, eglContext)
            }
            EGL14.eglDestroySurface(eglDisplay, windowSurface)
            windowSurface = EGL14.EGL_NO_SURFACE
        }
    }

    private fun makeSurfaceCurrent(surface: EGLSurface): Boolean {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglContext == EGL14.EGL_NO_CONTEXT || surface == EGL14.EGL_NO_SURFACE) {
            return false
        }
        return EGL14.eglMakeCurrent(eglDisplay, surface, surface, eglContext)
    }

    private fun createQuadGeometry(): Boolean {
        val vertices = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val buffer: FloatBuffer = ByteBuffer
            .allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertices)
        buffer.position(0)

        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        quadVao = vaos[0]
        quadVbo = vbos[0]

        GLES30.glBindVertexArray(quadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, buffer, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
        GLES30.glBindVertexArray(0)
        return quadVao != 0 && quadVbo != 0
    }

    private fun renderDisplayOnly() {
        if (!makeSurfaceCurrent(windowSurface)) return
        pipeline.drawDisplay(viewportWidth, viewportHeight, quadVao)
        EGL14.eglSwapBuffers(eglDisplay, windowSurface)
    }

    private fun markHardwareUnsupported() {
        if (failed) return
        failed = true
        unscheduleFrame()
        tearDownGlResources()
        mainHandler.post { onHardwareUnsupported() }
    }

    private fun tearDownGlResources() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglContext != EGL14.EGL_NO_CONTEXT && pbufferSurface != EGL14.EGL_NO_SURFACE) {
            EGL14.eglMakeCurrent(eglDisplay, pbufferSurface, pbufferSurface, eglContext)
            pipeline.disposeAll()
            if (quadVbo != 0) GLES30.glDeleteBuffers(1, intArrayOf(quadVbo), 0)
            if (quadVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(quadVao), 0)
            quadVbo = 0
            quadVao = 0
        }
        destroyWindowSurface()
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, pbufferSurface)
                pbufferSurface = EGL14.EGL_NO_SURFACE
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                eglContext = EGL14.EGL_NO_CONTEXT
            }
            EGL14.eglTerminate(eglDisplay)
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }
        initialized = false
    }
}
