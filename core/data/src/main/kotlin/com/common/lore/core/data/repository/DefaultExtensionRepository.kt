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
package com.common.lore.core.data.repository

import android.net.Uri
import com.common.lore.core.browser.ExtensionController
import com.common.lore.core.common.network.di.ApplicationScope
import com.common.lore.core.data.extensions.ExtensionCatalogDiskCache
import com.common.lore.core.data.extensions.ExtensionFileStagingDataSource
import com.common.lore.core.data.extensions.ExtensionUpdateScheduler
import com.common.lore.core.database.dao.ExtensionUpdateAttemptDao
import com.common.lore.core.database.model.asEntity
import com.common.lore.core.database.model.asExternalModel
import com.common.lore.core.model.data.Extension
import com.common.lore.core.model.data.ExtensionAction
import com.common.lore.core.model.data.ExtensionCancellableInstall
import com.common.lore.core.model.data.ExtensionDisabledReason
import com.common.lore.core.model.data.ExtensionInstallMethod
import com.common.lore.core.model.data.ExtensionOptionsPageRequest
import com.common.lore.core.model.data.ExtensionPopupSession
import com.common.lore.core.model.data.ExtensionProcessState
import com.common.lore.core.model.data.ExtensionPromptRequest
import com.common.lore.core.model.data.ExtensionUpdateAttempt
import com.common.lore.core.model.data.ExtensionUpdateStatus
import com.common.lore.core.model.data.PendingExtensionUpdate
import com.common.lore.core.network.AmoCatalogNetworkDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class DefaultExtensionRepository @Inject constructor(
    private val extensionController: ExtensionController,
    private val amoCatalogNetworkDataSource: AmoCatalogNetworkDataSource,
    private val catalogDiskCache: ExtensionCatalogDiskCache,
    private val fileStagingDataSource: ExtensionFileStagingDataSource,
    private val updateAttemptDao: ExtensionUpdateAttemptDao,
    private val userDataRepository: UserDataRepository,
    private val updateScheduler: Optional<ExtensionUpdateScheduler>,
    @ApplicationScope private val appScope: CoroutineScope,
) : ExtensionRepository {

    private val catalogMutex = Mutex()
    private val catalogExtensions = MutableStateFlow<List<Extension>>(emptyList())
    private var activeCancellableInstall: ExtensionCancellableInstall? = null
    private var activeStagedFile: File? = null
    private var lastCollectionKey: Pair<String, String>? = null

    init {
        appScope.launch {
            extensionController.installedExtensions.collect { installed ->
                syncUpdateSchedules(installed)
            }
        }
    }

    override val extensions: Flow<List<Extension>> = combine(
        extensionController.installedExtensions,
        catalogExtensions,
    ) { installed, catalog ->
        mergeExtensions(installed, catalog)
    }

    override val activeTabActions: Flow<List<ExtensionAction>> = extensionController.activeTabActions
    override val pendingUpdates: StateFlow<Map<String, PendingExtensionUpdate>> = extensionController.pendingUpdates
    override val processState: StateFlow<ExtensionProcessState> = extensionController.processState
    override val activePromptRequest: StateFlow<ExtensionPromptRequest?> = extensionController.activePromptRequest
    override val activePopupSession: StateFlow<ExtensionPopupSession?> = extensionController.activePopupSession
    override val activeOptionsPageRequest: StateFlow<ExtensionOptionsPageRequest?> =
        extensionController.activeOptionsPageRequest

    override suspend fun getExtensions(allowCache: Boolean): Result<List<Extension>> {
        extensionController.awaitInitialized()
        val installed = extensionController.installedExtensions.value
        val catalogResult = fetchOrLoadCatalog(
            allowCache = allowCache,
            useFastTimeout = installed.isNotEmpty(),
        )
        return catalogResult.fold(
            onSuccess = { catalog ->
                catalogExtensions.value = catalog
                Result.success(mergeExtensions(installed, catalog))
            },
            onFailure = { error ->
                if (installed.isNotEmpty()) {
                    Result.success(mergeExtensions(installed, catalogExtensions.value))
                } else {
                    Result.failure(error)
                }
            },
        )
    }

    override suspend fun getExtensionById(extensionId: String): Extension? {
        extensionController.awaitInitialized()
        val current = mergeExtensions(
            installed = extensionController.installedExtensions.value,
            catalog = catalogExtensions.value,
        )
        current.firstOrNull { it.id == extensionId }?.let { return it }

        val lang = currentLanguageTag()
        val remote = amoCatalogNetworkDataSource.searchAddonByGuid(extensionId, lang)
        if (remote != null) {
            catalogExtensions.value = (catalogExtensions.value + remote).distinctBy { it.id }
        }
        return remote
    }

    override fun startInstallFromCatalog(extension: Extension) {
        if (extension.downloadUrl.isBlank()) return
        installFromUrl(
            url = extension.downloadUrl,
            name = extension.displayName(currentLanguageTag()),
            iconUrl = extension.iconUrl.ifBlank { null },
            method = ExtensionInstallMethod.MANAGER,
        )
    }

    override fun installFromUrl(
        url: String,
        name: String?,
        iconUrl: String?,
        method: ExtensionInstallMethod,
    ) {
        activeCancellableInstall?.cancel()
        activeCancellableInstall = extensionController.installExtension(
            url = url,
            method = method,
            name = name,
            iconUrl = iconUrl,
            onComplete = { result ->
                result.onSuccess { installed ->
                    updateScheduler.ifPresent { scheduler ->
                        scheduler.schedulePeriodicUpdate(installed.id)
                    }
                }
            },
        )
    }

    override suspend fun installFromContentUri(uriString: String): Result<Unit> {
        val stagedResult = fileStagingDataSource.stageContentUri(uriString)
        val stagedFile = stagedResult.getOrElse { return Result.failure(it) }
        activeCancellableInstall?.cancel()
        val prevStaged = activeStagedFile
        activeStagedFile = stagedFile
        if (prevStaged != null && prevStaged != stagedFile) {
            appScope.launch { fileStagingDataSource.deleteStagedFile(prevStaged) }
        }
        val fileUri = Uri.fromFile(stagedFile).toString()
        activeCancellableInstall = extensionController.installExtension(
            url = fileUri,
            method = ExtensionInstallMethod.FROM_FILE,
            name = stagedFile.name,
            iconUrl = null,
            onComplete = { result ->
                appScope.launch {
                    fileStagingDataSource.deleteStagedFile(stagedFile)
                    if (activeStagedFile == stagedFile) {
                        activeStagedFile = null
                    }
                }
                result.onSuccess { installed ->
                    updateScheduler.ifPresent { scheduler ->
                        scheduler.schedulePeriodicUpdate(installed.id)
                    }
                }
            },
        )
        return Result.success(Unit)
    }

    override fun cancelActiveInstall() {
        activeCancellableInstall?.cancel()
        activeCancellableInstall = null
        val staged = activeStagedFile
        activeStagedFile = null
        if (staged != null) {
            appScope.launch { fileStagingDataSource.deleteStagedFile(staged) }
        }
    }

    override suspend fun uninstallExtension(extensionId: String): Result<Unit> {
        val result = extensionController.uninstallExtension(extensionId)
        if (result.isSuccess) {
            updateAttemptDao.deleteByExtensionId(extensionId)
            updateScheduler.ifPresent { it.cancelPeriodicUpdate(extensionId) }
        }
        return result
    }

    override suspend fun setExtensionEnabled(
        extensionId: String,
        enabled: Boolean,
        fromAppSupport: Boolean,
    ): Result<Extension> {
        val result = extensionController.setExtensionEnabled(extensionId, enabled, fromAppSupport)
        if (result.isSuccess) {
            updateSupportedWorkerRegistration()
        }
        return result
    }

    override suspend fun setAllowedInPrivateBrowsing(
        extensionId: String,
        allowed: Boolean,
    ): Result<Extension> = extensionController.setAllowedInPrivateBrowsing(extensionId, allowed)

    override suspend fun addOptionalPermissions(
        extensionId: String,
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String>,
    ): Result<Extension> = extensionController.addOptionalPermissions(
        extensionId = extensionId,
        permissions = permissions,
        origins = origins,
        dataCollectionPermissions = dataCollectionPermissions,
    )

    override suspend fun removeOptionalPermissions(
        extensionId: String,
        permissions: List<String>,
        origins: List<String>,
        dataCollectionPermissions: List<String>,
    ): Result<Extension> = extensionController.removeOptionalPermissions(
        extensionId = extensionId,
        permissions = permissions,
        origins = origins,
        dataCollectionPermissions = dataCollectionPermissions,
    )

    override suspend fun checkAndApplyUpdate(extensionId: String): ExtensionUpdateAttempt {
        extensionController.awaitInitialized()
        val outcome = extensionController.checkAndApplyUpdate(extensionId)
        val attempt = ExtensionUpdateAttempt(
            extensionId = extensionId,
            attemptEpochMs = System.currentTimeMillis(),
            status = outcome.status,
            errorMessage = outcome.errorMessage,
        )
        if (outcome.status != ExtensionUpdateStatus.NOT_INSTALLED) {
            updateAttemptDao.upsert(attempt.asEntity())
        }
        return attempt
    }

    override suspend fun getLastUpdateAttempt(extensionId: String): ExtensionUpdateAttempt? = updateAttemptDao.getByExtensionId(extensionId)?.asExternalModel()

    override fun observeLastUpdateAttempt(extensionId: String): Flow<ExtensionUpdateAttempt?> = updateAttemptDao.observeByExtensionId(extensionId).map { it?.asExternalModel() }

    override fun triggerAction(extensionId: String, isPageAction: Boolean) {
        extensionController.triggerAction(extensionId, isPageAction)
    }

    override fun resolveInstallPermissions(
        instanceId: String,
        granted: Boolean,
        allowInPrivateBrowsing: Boolean,
        allowTechnicalAndInteractionData: Boolean,
    ) {
        extensionController.resolveInstallPermissions(
            instanceId = instanceId,
            granted = granted,
            allowInPrivateBrowsing = allowInPrivateBrowsing,
            allowTechnicalAndInteractionData = allowTechnicalAndInteractionData,
        )
    }

    override fun resolveOptionalPermissions(instanceId: String, granted: Boolean) {
        extensionController.resolveOptionalPermissions(instanceId, granted)
    }

    override fun reviewPendingUpdate(extensionId: String) {
        extensionController.reviewPendingUpdate(extensionId)
    }

    override fun resolvePendingUpdate(instanceId: String, granted: Boolean) {
        extensionController.resolvePendingUpdate(instanceId, granted)
    }

    override fun dismissPendingUpdate(extensionId: String) {
        extensionController.dismissPendingUpdate(extensionId)
    }

    override fun dismissPrompt(instanceId: String?) {
        extensionController.dismissPrompt(instanceId)
    }

    override fun closePopupSession(extensionId: String) {
        extensionController.closePopupSession(extensionId)
    }

    override fun consumeOptionsPageRequest(instanceId: String) {
        extensionController.consumeOptionsPageRequest(instanceId)
    }

    override fun setOptionsPageSuppression(suppressed: Boolean) {
        extensionController.setOptionsPageSuppression(suppressed)
    }

    override fun retryExtensionProcessSpawning() {
        extensionController.retryExtensionProcessSpawning()
    }

    override fun continueWithExtensionsDisabled() {
        extensionController.continueWithExtensionsDisabled()
    }

    override suspend fun invalidateCatalogCache() {
        catalogMutex.withLock {
            catalogDiskCache.clearAll()
            catalogExtensions.value = emptyList()
        }
    }

    private suspend fun fetchOrLoadCatalog(
        allowCache: Boolean,
        useFastTimeout: Boolean,
    ): Result<List<Extension>> = catalogMutex.withLock {
        val userData = userDataRepository.userData.first()
        val (owner, collection) = if (userData.isCustomAmoCollectionActive) {
            userData.customAmoUser.trim() to userData.customAmoCollection.trim()
        } else {
            AmoCatalogNetworkDataSource.DEFAULT_COLLECTION_USER to AmoCatalogNetworkDataSource.DEFAULT_COLLECTION_NAME
        }
        val currentKey = owner to collection
        if (lastCollectionKey != null && lastCollectionKey != currentKey) {
            catalogDiskCache.clearAll()
        }
        lastCollectionKey = currentKey
        val lang = currentLanguageTag()

        if (allowCache) {
            val cachedJson = catalogDiskCache.readValidCache(owner, collection, lang)
            if (cachedJson != null) {
                val parsed = runCatching { amoCatalogNetworkDataSource.parseCollectionJson(cachedJson, lang) }.getOrNull()
                if (parsed != null) {
                    return@withLock Result.success(parsed)
                }
            }
        }

        try {
            val fetched = amoCatalogNetworkDataSource.fetchCollectionAddons(
                collectionUser = owner,
                collectionName = collection,
                lang = lang,
                useFastTimeout = useFastTimeout,
            )
            catalogDiskCache.write(owner, collection, lang, fetched.rawJson)
            Result.success(fetched.extensions)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (io: IOException) {
            val fallback = catalogDiskCache.readFallbackCache(owner, collection, lang)
            if (fallback != null) {
                val (json, fallbackLang) = fallback
                val parsed = runCatching {
                    amoCatalogNetworkDataSource.parseCollectionJson(json, fallbackLang)
                }.getOrNull()
                if (parsed != null) {
                    return@withLock Result.success(parsed)
                }
            }
            Result.failure(io)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun updateSupportedWorkerRegistration() {
        syncUpdateSchedules(extensionController.installedExtensions.value)
    }

    private fun syncUpdateSchedules(installed: List<Extension>) {
        val visible = installed.filter { it.isInstalled && it.installedState?.isBuiltIn != true }
        var hasUnsupported = false
        updateScheduler.ifPresent { scheduler ->
            for (ext in visible) {
                val state = ext.installedState ?: continue
                if (state.disabledReason == ExtensionDisabledReason.UNSUPPORTED) {
                    hasUnsupported = true
                } else if (state.supported) {
                    scheduler.schedulePeriodicUpdate(ext.id)
                }
            }
            if (hasUnsupported) {
                scheduler.scheduleSupportedExtensionsCheck()
            } else {
                scheduler.cancelSupportedExtensionsCheck()
            }
        }
    }

    private fun mergeExtensions(
        installed: List<Extension>,
        catalog: List<Extension>,
    ): List<Extension> {
        val catalogById = catalog.associateBy { it.id }
        val installedIds = installed.map { it.id }.toSet()

        val mergedInstalled = installed.map { inst ->
            val cat = catalogById[inst.id]
            if (cat == null) {
                inst
            } else {
                inst.copy(
                    author = inst.author ?: cat.author,
                    translatableName = cat.translatableName.ifEmpty { inst.translatableName },
                    translatableDescription = cat.translatableDescription.ifEmpty { inst.translatableDescription },
                    translatableSummary = cat.translatableSummary.ifEmpty { inst.translatableSummary },
                    defaultLocale = cat.defaultLocale.ifBlank { inst.defaultLocale },
                    iconUrl = inst.iconUrl.ifBlank { cat.iconUrl },
                    homepageUrl = inst.homepageUrl.ifBlank { cat.homepageUrl },
                    detailUrl = inst.detailUrl.ifBlank { cat.detailUrl },
                    ratingUrl = inst.ratingUrl.ifBlank { cat.ratingUrl },
                    rating = inst.rating ?: cat.rating,
                    createdAt = inst.createdAt.ifBlank { cat.createdAt },
                    updatedAt = inst.updatedAt.ifBlank { cat.updatedAt },
                )
            }
        }

        val recommendedOnly = catalog.filterNot { it.id in installedIds }
        return mergedInstalled + recommendedOnly
    }

    private fun currentLanguageTag(): String = Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
}
