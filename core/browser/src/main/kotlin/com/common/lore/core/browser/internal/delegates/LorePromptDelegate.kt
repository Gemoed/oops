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
package com.common.lore.core.browser.internal.delegates

import android.content.Context
import android.net.Uri
import com.common.lore.core.browser.internal.security.SessionPermissionStore
import com.common.lore.core.browser.internal.state.PendingInteraction
import com.common.lore.core.browser.internal.state.TabScopedInteractionQueue
import com.common.lore.core.model.browser.BrowserInteractionRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PromptDelegate.AlertPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.AuthPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.BasePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.BeforeUnloadPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.ButtonPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.ChoicePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.ColorPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.DateTimePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.FilePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PopupPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse
import org.mozilla.geckoview.GeckoSession.PromptDelegate.RepostConfirmPrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.TextPrompt
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles core web prompts (`alert`, `confirm`, `prompt`, `choice`, `datetime`, `color`,
 * HTTP auth, `beforeunload`, repost confirm, popup confirm, and `content://`-backed file uploads)
 * with tab-scoped cancellation and single-resolution completion guards.
 */
internal class LorePromptDelegate(
    private val appContext: Context,
    private val appScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val interactionQueue: TabScopedInteractionQueue,
    private val tabId: String = "",
    private val originProvider: () -> String = { "" },
) : GeckoSession.PromptDelegate {

    override fun onAlertPrompt(
        session: GeckoSession,
        prompt: AlertPrompt,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            interaction = PendingInteraction.ScriptAlert(
                request = BrowserInteractionRequest.ScriptAlert(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    message = prompt.message.orEmpty(),
                ),
                onDismiss = { dismissSafely(prompt, result, completed) },
            ),
            tabId = tabId,
            origin = currentOrigin(),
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
            interaction = PendingInteraction.ScriptConfirm(
                request = BrowserInteractionRequest.ScriptConfirm(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    message = prompt.message.orEmpty(),
                ),
                onResolve = { accepted ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        val button = if (accepted) ButtonPrompt.Type.POSITIVE else ButtonPrompt.Type.NEGATIVE
                        result.complete(prompt.confirm(button))
                    }
                },
                onCancel = { dismissSafely(prompt, result, completed) },
            ),
            tabId = tabId,
            origin = currentOrigin(),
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
            interaction = PendingInteraction.ScriptPrompt(
                request = BrowserInteractionRequest.ScriptPrompt(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    message = prompt.message.orEmpty(),
                    defaultValue = prompt.defaultValue.orEmpty(),
                ),
                onResolve = { value ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        result.complete(if (value != null) prompt.confirm(value) else prompt.dismiss())
                    }
                },
            ),
            tabId = tabId,
            origin = currentOrigin(),
        )
        return result
    }

    override fun onChoicePrompt(
        session: GeckoSession,
        prompt: ChoicePrompt,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()
        val mappedChoices = prompt.choices?.map { mapChoiceOption(it) }.orEmpty()

        interactionQueue.enqueue(
            interaction = PendingInteraction.ChoicePrompt(
                request = BrowserInteractionRequest.ChoicePrompt(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    message = prompt.message.orEmpty(),
                    allowMultiple = prompt.type == ChoicePrompt.Type.MULTIPLE,
                    choices = mappedChoices,
                ),
                onResolve = { selectedIds ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        val response = when {
                            selectedIds == null -> prompt.dismiss()
                            prompt.type == ChoicePrompt.Type.MULTIPLE -> prompt.confirm(selectedIds.toTypedArray())
                            else -> selectedIds.firstOrNull()?.let { prompt.confirm(it) } ?: prompt.dismiss()
                        }
                        result.complete(response)
                    }
                },
            ),
            tabId = tabId,
            origin = currentOrigin(),
        )
        return result
    }

    override fun onDateTimePrompt(
        session: GeckoSession,
        prompt: DateTimePrompt,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            interaction = PendingInteraction.DateTimePrompt(
                request = BrowserInteractionRequest.DateTimePrompt(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    type = prompt.type,
                    defaultValue = prompt.defaultValue.orEmpty(),
                    minValue = prompt.minValue.orEmpty(),
                    maxValue = prompt.maxValue.orEmpty(),
                    stepValue = prompt.stepValue.orEmpty(),
                ),
                onResolve = { value ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        result.complete(if (value != null) prompt.confirm(value) else prompt.dismiss())
                    }
                },
            ),
            tabId = tabId,
            origin = currentOrigin(),
        )
        return result
    }

    override fun onColorPrompt(
        session: GeckoSession,
        prompt: ColorPrompt,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            interaction = PendingInteraction.ColorPrompt(
                request = BrowserInteractionRequest.ColorPrompt(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    defaultValue = prompt.defaultValue.orEmpty(),
                    predefinedValues = prompt.predefinedValues?.toList().orEmpty(),
                ),
                onResolve = { color ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        result.complete(if (color != null) prompt.confirm(color) else prompt.dismiss())
                    }
                },
            ),
            tabId = tabId,
            origin = currentOrigin(),
        )
        return result
    }

    override fun onAuthPrompt(
        session: GeckoSession,
        prompt: AuthPrompt,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()
        val onlyPassword = (prompt.authOptions.flags and AuthPrompt.AuthOptions.Flags.ONLY_PASSWORD) != 0

        interactionQueue.enqueue(
            interaction = PendingInteraction.AuthPrompt(
                request = BrowserInteractionRequest.AuthPrompt(
                    requestId = requestId,
                    title = prompt.title.orEmpty(),
                    message = prompt.message.orEmpty(),
                    onlyPassword = onlyPassword,
                    defaultUsername = prompt.authOptions.username.orEmpty(),
                ),
                onResolve = { username, password ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        val response = when {
                            password == null -> prompt.dismiss()
                            onlyPassword -> prompt.confirm(password)
                            else -> prompt.confirm(username.orEmpty(), password)
                        }
                        result.complete(response)
                    }
                },
            ),
            tabId = tabId,
            origin = currentOrigin(),
        )
        return result
    }

    override fun onBeforeUnloadPrompt(
        session: GeckoSession,
        prompt: BeforeUnloadPrompt,
    ): GeckoResult<PromptResponse> = enqueueAllowDenyPrompt(
        prompt = prompt,
        title = prompt.title.orEmpty().ifBlank { "Leave site?" },
        message = "Changes you made may not be saved.",
        confirm = prompt::confirm,
    )

    override fun onRepostConfirmPrompt(
        session: GeckoSession,
        prompt: RepostConfirmPrompt,
    ): GeckoResult<PromptResponse> = enqueueAllowDenyPrompt(
        prompt = prompt,
        title = prompt.title.orEmpty().ifBlank { "Confirm form resubmission?" },
        message = "Resending may repeat actions you already submitted.",
        confirm = prompt::confirm,
    )

    override fun onPopupPrompt(
        session: GeckoSession,
        prompt: PopupPrompt,
    ): GeckoResult<PromptResponse> = enqueueAllowDenyPrompt(
        prompt = prompt,
        title = prompt.title.orEmpty().ifBlank { "Allow pop-up?" },
        message = prompt.targetUri.orEmpty(),
        confirm = prompt::confirm,
    )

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
        val stagedUris = mutableListOf<Uri>()

        interactionQueue.enqueue(
            interaction = PendingInteraction.FileUpload(
                request = BrowserInteractionRequest.FileUpload(
                    requestId = requestId,
                    mimeTypes = prompt.mimeTypes?.toList().orEmpty(),
                    allowMultiple = prompt.type == FilePrompt.Type.MULTIPLE,
                    capture = prompt.capture,
                ),
                onResolve = { uriStrings ->
                    if (!completed.compareAndSet(false, true)) return@FileUpload
                    if (uriStrings.isEmpty()) {
                        dismissSafely(prompt, result, AtomicBoolean(false))
                        return@FileUpload
                    }

                    appScope.launch {
                        val fileUris = withContext(ioDispatcher) {
                            UploadTempFileCopier.cleanupStaleUploads(appContext)
                            uriStrings.mapNotNull { raw ->
                                // Security: only stage explicit content:// URIs; never expose app-internal file:// paths.
                                UploadTempFileCopier.toFileUri(appContext, Uri.parse(raw))
                            }
                        }
                        stagedUris.addAll(fileUris)
                        if (prompt.isComplete) {
                            withContext(ioDispatcher) { UploadTempFileCopier.deleteStagedFiles(fileUris) }
                            return@launch
                        }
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
            tabId = tabId,
            origin = currentOrigin(),
            cleanup = {
                if (stagedUris.isNotEmpty()) {
                    appScope.launch(ioDispatcher) {
                        UploadTempFileCopier.deleteStagedFiles(stagedUris)
                    }
                }
            },
        )
        return result
    }

    private fun enqueueAllowDenyPrompt(
        prompt: BasePrompt,
        title: String,
        message: String,
        confirm: (AllowOrDeny) -> PromptResponse,
    ): GeckoResult<PromptResponse> {
        val result = GeckoResult<PromptResponse>()
        val completed = AtomicBoolean(false)
        val requestId = UUID.randomUUID().toString()

        interactionQueue.enqueue(
            interaction = PendingInteraction.ScriptConfirm(
                request = BrowserInteractionRequest.ScriptConfirm(
                    requestId = requestId,
                    title = title,
                    message = message,
                ),
                onResolve = { accepted ->
                    if (completed.compareAndSet(false, true) && !prompt.isComplete) {
                        result.complete(
                            confirm(if (accepted) AllowOrDeny.ALLOW else AllowOrDeny.DENY),
                        )
                    }
                },
                onCancel = { dismissSafely(prompt, result, completed) },
            ),
            tabId = tabId,
            origin = currentOrigin(),
        )
        return result
    }

    private fun mapChoiceOption(choice: ChoicePrompt.Choice): BrowserInteractionRequest.ChoiceOption = BrowserInteractionRequest.ChoiceOption(
        id = choice.id,
        label = choice.label.orEmpty(),
        selected = choice.selected,
        disabled = choice.disabled,
        isSeparator = choice.separator,
        children = choice.items?.map { mapChoiceOption(it) }.orEmpty(),
    )

    private fun dismissSafely(
        prompt: BasePrompt,
        result: GeckoResult<PromptResponse>,
        completed: AtomicBoolean,
    ) {
        if (completed.compareAndSet(false, true) && !prompt.isComplete) {
            result.complete(prompt.dismiss())
        }
    }

    private fun currentOrigin(): String = SessionPermissionStore.extractOrigin(originProvider())
}
