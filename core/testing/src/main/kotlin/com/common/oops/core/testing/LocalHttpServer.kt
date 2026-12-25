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
package com.common.oops.core.testing

import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight loopback HTTP/1.1 fixture server for OkHttp contract tests.
 *
 * Uses plain [ServerSocket] so it compiles against the Android bootclasspath (which does not
 * expose `com.sun.net.httpserver`) while remaining a JVM/unit-test-only helper.
 */
class LocalHttpServer(
    private val handler: (HttpRequest) -> HttpResponse,
) : Closeable {

    data class HttpRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: String,
    )

    data class HttpResponse(
        val statusCode: Int = 200,
        val body: String = "",
        val headers: Map<String, String> = emptyMap(),
    )

    private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val executor: ExecutorService = Executors.newCachedThreadPool()
    private val running = AtomicBoolean(true)
    private val requestCounter = AtomicInteger(0)
    private val recordedRequests = Collections.synchronizedList(mutableListOf<HttpRequest>())

    val port: Int get() = serverSocket.localPort
    val baseUrl: String get() = "http://127.0.0.1:$port"
    val requests: List<HttpRequest> get() = recordedRequests.toList()
    val requestCount: Int get() = requestCounter.get()

    init {
        executor.execute { acceptLoop() }
    }

    private fun acceptLoop() {
        while (running.get()) {
            val socket = try {
                serverSocket.accept()
            } catch (_: Throwable) {
                break
            }
            executor.execute { socket.use { handleConnection(it) } }
        }
    }

    private fun handleConnection(socket: Socket) {
        socket.soTimeout = SOCKET_TIMEOUT_MS
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(' ')
        if (parts.size < 2) return
        val method = parts[0]
        val path = parts[1]
        val headers = linkedMapOf<String, String>()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            val separator = line.indexOf(':')
            if (separator > 0) {
                headers[line.substring(0, separator).trim().lowercase()] =
                    line.substring(separator + 1).trim()
            }
        }
        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        val body = if (contentLength > 0) {
            val buffer = CharArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val count = reader.read(buffer, read, contentLength - read)
                if (count <= 0) break
                read += count
            }
            String(buffer, 0, read)
        } else {
            ""
        }
        val request = HttpRequest(method = method, path = path, headers = headers, body = body)
        requestCounter.incrementAndGet()
        recordedRequests.add(request)
        val response = runCatching { handler(request) }.getOrElse {
            HttpResponse(statusCode = 500, body = it.message.orEmpty())
        }
        writeResponse(socket.getOutputStream(), response)
    }

    private fun writeResponse(output: OutputStream, response: HttpResponse) {
        val bodyBytes = response.body.toByteArray(Charsets.UTF_8)
        val builder = StringBuilder()
        builder.append("HTTP/1.1 ${response.statusCode} ${reasonPhrase(response.statusCode)}\r\n")
        builder.append("Content-Type: application/json\r\n")
        response.headers.forEach { (name, value) ->
            builder.append("$name: $value\r\n")
        }
        builder.append("Content-Length: ${bodyBytes.size}\r\n")
        builder.append("Connection: close\r\n\r\n")
        output.write(builder.toString().toByteArray(Charsets.US_ASCII))
        output.write(bodyBytes)
        output.flush()
    }

    private fun reasonPhrase(statusCode: Int): String = when (statusCode) {
        200 -> "OK"
        201 -> "Created"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        429 -> "Too Many Requests"
        500 -> "Internal Server Error"
        503 -> "Service Unavailable"
        else -> "Status"
    }

    override fun close() {
        running.set(false)
        runCatching { serverSocket.close() }
        executor.shutdownNow()
    }

    companion object {
        private const val SOCKET_TIMEOUT_MS = 5_000
    }
}
