/*
 * Copyright 2026 Lore Project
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
package com.common.lore.core.browser.internal

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.common.lore.core.model.browser.BrowserInteractionRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PromptDelegate.AlertPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.BasePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.ButtonPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.FilePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse
import org.mozilla.geckoview.GeckoSession.PromptDelegate.TextPrompt
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles strictly Phase 1 essential webpage prompts (`alert`, `confirm`, `prompt`, and
 * `SINGLE`/`MULTIPLE` file uploads) with single-resolution completion guards.
 */
internal class LorePromptDelegate(
    private val appContext: Context,
    private val appScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val interactionQueue: InteractionQueue,
) : GeckoSession.PromptDelegate {

    override fun onAlertPrompt(
        session: GeckoSession,
        prompt: AlertPrompt,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            PendingInteraction.ScriptAlert(
                request = BrowserInteractionRequest.ScriptAlert(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    message = prompt.message.orEmpty(),
                ),
                onDismiss = {
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        result.complete(prompt.dismiss())
                    }
                },
            ),
        )
        return result
    }

    override fun onButtonPrompt(
        session: GeckoSession,
        prompt: ButtonPrompt,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            PendingInteraction.ScriptConfirm(
                request = BrowserInteractionRequest.ScriptConfirm(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    message = prompt.message.orEmpty(),
                ),
                onResolve = { accepted ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        val button = if (accepted) {
                            ButtonPrompt.Type.POSITIVE
                        } else {
                            ButtonPrompt.Type.NEGATIVE
                        }
                        result.complete(prompt.confirm(button))
                    }
                },
                onCancel = {
                    dismissSafely(prompt, result, completed)
                },
            ),
        )
        return result
    }

    override fun onTextPrompt(
        session: GeckoSession,
        prompt: TextPrompt,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            PendingInteraction.ScriptPrompt(
                request = BrowserInteractionRequest.ScriptPrompt(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    message = prompt.message.orEmpty(),
                    defaultValue = prompt.defaultValue.orEmpty(),
                ),
                onResolve = { value ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        val response = if (value != null) {
                            prompt.confirm(value)
                        } else {
                            prompt.dismiss()
                        }
                        result.complete(response)
                    }
                },
            ),
        )
        return result
    }

    override fun onFilePrompt(
        session: GeckoSession,
        prompt: FilePrompt,
    ): GeckoResult<PromptResponse> {
        if (prompt.type == FilePrompt.Type.FOLDER) {
            return GeckoResult.fromValue(prompt.dismiss())
        }

        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            PendingInteraction.FileUpload(
                request = BrowserInteractionRequest.FileUpload(
                    requestId = requestId,
                    mimeTypes = prompt.mimeTypes?.toList().orEmpty(),
                    allowMultiple = prompt.type == FilePrompt.Type.MULTIPLE,
                ),
                onResolve = { uriStrings ->
                    if (!completed.compareAndSet(false, true)) return@FileUpload
                    if (uriStrings.isEmpty()) {
                        if (!prompt.isComplete) {
                            result.complete(prompt.dismiss())
                        }
                        return@FileUpload
                    }

                    appScope.launch {
                        val fileUris = withContext(ioDispatcher) {
                            uriStrings.mapNotNull { raw ->
                                val parsed = Uri.parse(raw)
                                if ("file".equals(parsed.scheme, ignoreCase = true)) {
                                    parsed
                                } else {
                                    toFileUri(appContext, parsed)
                                }
                            }
                        }
                        if (prompt.isComplete) return@launch
                        val response = when {
                            fileUris.isEmpty() -> prompt.dismiss()

                            prompt.type == FilePrompt.Type.MULTIPLE ->
                                prompt.confirm(appContext, fileUris.toTypedArray())

                            else -> prompt.confirm(appContext, fileUris.first())
                        }
                        result.complete(response)
                    }
                },
            ),
        )
        return result
    }

    private fun dismissSafely(
        prompt: BasePrompt,
        result: GeckoResult<PromptResponse>,
        completed: AtomicBoolean,
    ) {
        if (completed.compareAndSet(false, true) && !prompt.isComplete) {
            result.complete(prompt.dismiss())
        }
    }

    private fun toFileUri(context: Context, uri: Uri): Uri? {
        val uploadDir = File(context.cacheDir, UPLOADS_DIR_NAME)
        if (!uploadDir.exists() && !uploadDir.mkdirs()) return null

        val resolver = context.contentResolver
        val rawName = queryDisplayName(resolver, uri)
            ?: generateFileName(extensionFromUri(resolver, uri))
        val safeName = "${UUID.randomUUID()}_${rawName.replace(Regex("[^a-zA-Z0-9._-]+"), "_")}"
        val targetFile = File(uploadDir, safeName)

        return if (copyUriToFile(resolver, uri, targetFile)) {
            Uri.fromFile(targetFile)
        } else {
            null
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull()

    private fun extensionFromUri(resolver: ContentResolver, uri: Uri): String? {
        val mimeType = resolver.getType(uri) ?: return null
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
    }

    private fun generateFileName(extension: String?): String {
        val id = UUID.randomUUID().toString().replace("-", "")
        return if (extension.isNullOrBlank()) id else "$id.$extension"
    }

    private fun copyUriToFile(
        resolver: ContentResolver,
        uri: Uri,
        target: File,
    ): Boolean = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output)
            }
            true
        } ?: false
    }.getOrDefault(false)

    private companion object {
        const val UPLOADS_DIR_NAME = "uploads"
    }
}
