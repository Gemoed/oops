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

import android.opengl.GLES20
import android.opengl.GLES30

internal class GlFboTarget(
    val width: Int,
    val height: Int,
    val textureId: Int,
    val fboId: Int,
) {
    fun dispose() {
        GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
        GLES30.glDeleteTextures(1, intArrayOf(textureId), 0)
    }
}

internal class GlPingPongTarget(
    var read: GlFboTarget,
    var write: GlFboTarget,
) {
    fun swap() {
        val tmp = read
        read = write
        write = tmp
    }

    fun dispose() {
        read.dispose()
        write.dispose()
    }
}

internal class GlProgramHandle(
    val id: Int,
) {
    private val uniformLocations = HashMap<String, Int>(8)

    fun uniform(name: String): Int = uniformLocations.getOrPut(name) { GLES30.glGetUniformLocation(id, name) }

    fun dispose() {
        GLES30.glDeleteProgram(id)
    }
}

internal fun supportsRgba16fRenderTarget(): Boolean {
    val versionStr = GLES30.glGetString(GLES30.GL_VERSION) ?: return false
    if (!versionStr.contains("OpenGL ES 3.")) return false

    val extStr = GLES30.glGetString(GLES30.GL_EXTENSIONS).orEmpty()
    if (extStr.contains("GL_EXT_color_buffer_float") || extStr.contains("GL_EXT_color_buffer_half_float")) {
        return true
    }

    val numExt = IntArray(1)
    GLES30.glGetIntegerv(GLES30.GL_NUM_EXTENSIONS, numExt, 0)
    for (i in 0 until numExt[0]) {
        val ext = GLES30.glGetStringi(GLES30.GL_EXTENSIONS, i) ?: continue
        if (ext == "GL_EXT_color_buffer_float" || ext == "GL_EXT_color_buffer_half_float") {
            return true
        }
    }
    return false
}

internal fun createPingPongTarget(width: Int, height: Int): GlPingPongTarget? {
    val a = createFboTarget(width, height) ?: return null
    val b = createFboTarget(width, height)
    if (b == null) {
        a.dispose()
        return null
    }
    return GlPingPongTarget(a, b)
}

internal fun createFboTarget(width: Int, height: Int): GlFboTarget? {
    val texIds = IntArray(1)
    val fboIds = IntArray(1)
    GLES30.glGenTextures(1, texIds, 0)
    GLES30.glGenFramebuffers(1, fboIds, 0)
    val texId = texIds[0]
    val fboId = fboIds[0]

    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    GLES30.glTexImage2D(
        GLES30.GL_TEXTURE_2D,
        0,
        GLES30.GL_RGBA16F,
        width,
        height,
        0,
        GLES30.GL_RGBA,
        GLES30.GL_HALF_FLOAT,
        null,
    )

    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
    GLES30.glFramebufferTexture2D(
        GLES30.GL_FRAMEBUFFER,
        GLES30.GL_COLOR_ATTACHMENT0,
        GLES30.GL_TEXTURE_2D,
        texId,
        0,
    )
    val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
    if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glDeleteFramebuffers(1, fboIds, 0)
        GLES30.glDeleteTextures(1, texIds, 0)
        return null
    }

    GLES30.glViewport(0, 0, width, height)
    GLES30.glClearColor(0f, 0f, 0f, 1f)
    GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    return GlFboTarget(width, height, texId, fboId)
}

internal fun buildGlProgram(fragmentSource: String): GlProgramHandle? {
    val vs = compileGlShader(GLES30.GL_VERTEX_SHADER, FluidGlPrograms.QUAD_VERTEX_SHADER) ?: return null
    val fs = compileGlShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
    if (fs == null) {
        GLES30.glDeleteShader(vs)
        return null
    }
    val program = GLES30.glCreateProgram()
    GLES30.glAttachShader(program, vs)
    GLES30.glAttachShader(program, fs)
    GLES30.glBindAttribLocation(program, 0, "a_pos")
    GLES30.glLinkProgram(program)
    GLES30.glDeleteShader(vs)
    GLES30.glDeleteShader(fs)

    val status = IntArray(1)
    GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
    if (status[0] == GLES20.GL_FALSE) {
        GLES30.glDeleteProgram(program)
        return null
    }
    return GlProgramHandle(program)
}

private fun compileGlShader(type: Int, source: String): Int? {
    val shader = GLES30.glCreateShader(type)
    GLES30.glShaderSource(shader, source)
    GLES30.glCompileShader(shader)
    val status = IntArray(1)
    GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
    if (status[0] == GLES20.GL_FALSE) {
        GLES30.glDeleteShader(shader)
        return null
    }
    return shader
}
