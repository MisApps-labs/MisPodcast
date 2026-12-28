/*
 * Mis Podcast - Gestor y reproductor libre de podcasts para Android
 * Copyright (C) 2026 ferlagod
 *
 * Este programa es software libre: puedes redistribuirlo y/o modificarlo
 * bajo los términos de la Licencia Pública General de GNU tal como fue
 * publicada por la Free Software Foundation, ya sea la versión 3 de la
 * Licencia, o (a tu elección) cualquier versión posterior.
 *
 * Este programa se distribuye con la esperanza de que sea útil,
 * pero SIN NINGUNA GARANTÍA; ni siquiera la garantía implícita de
 * COMERCIABILIDAD o IDONEIDAD PARA UN PROPÓSITO PARTICULAR.
 * Consulta la Licencia Pública General de GNU para más detalles.
 *
 * Deberías haber recibido una copia de la Licencia Pública General de GNU
 * junto con este programa. Si no es así, consulta <https://www.gnu.org/licenses/>.
 */

package com.ferlagod.mispodcast.ui.viewmodel

import com.ferlagod.mispodcast.util.asUiText
import com.ferlagod.mispodcast.R
import android.app.Application
import android.net.Uri
import com.ferlagod.mispodcast.util.UiText
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ferlagod.mispodcast.data.backup.DatabaseBackupManager
import com.ferlagod.mispodcast.data.backup.OpmlExporter
import com.ferlagod.mispodcast.data.backup.OpmlImporter
import com.ferlagod.mispodcast.data.local.PodcastDatabase
import com.ferlagod.mispodcast.data.local.entities.PodcastEntity
import com.ferlagod.mispodcast.data.preferences.AppThemeMode
import com.ferlagod.mispodcast.data.preferences.UserPreferencesManager
import com.ferlagod.mispodcast.data.preferences.UserSettings
import com.ferlagod.mispodcast.data.repository.PodcastRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import com.ferlagod.mispodcast.sync.ConnectionDiagnostics
import com.ferlagod.mispodcast.sync.NextcloudLoginFlow
import com.ferlagod.mispodcast.sync.ServerKind
import com.ferlagod.mispodcast.sync.ServerUrl
import com.ferlagod.mispodcast.sync.TrustedCertificates

/**
 * ViewModel para la pantalla de configuración y ajustes de la aplicación.
 *
 * Gestiona el cambio de tema visual, idioma de la interfaz, frecuencias de sincronización en segundo plano,
 * credenciales de Nextcloud WebDAV y copias de seguridad de la base de datos y archivos OPML.
 */
class SettingsViewModel @JvmOverloads constructor(
    application: Application,
    private val preferencesManager: UserPreferencesManager = (application as com.ferlagod.mispodcast.MisPodcastApplication).container.preferencesManager,
    private val database: PodcastDatabase = (application as com.ferlagod.mispodcast.MisPodcastApplication).container.database,
    private val repository: PodcastRepository = (application as com.ferlagod.mispodcast.MisPodcastApplication).container.podcastRepository,
    private val nextcloudSyncManager: com.ferlagod.mispodcast.sync.NextcloudSyncManager = (application as com.ferlagod.mispodcast.MisPodcastApplication).container.nextcloudSyncManager
) : AndroidViewModel(application) {

    val userSettings: StateFlow<UserSettings> = preferencesManager.userSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _isProcessingBackup = MutableStateFlow(false)
    val isProcessingBackup: StateFlow<Boolean> = _isProcessingBackup.asStateFlow()

    private val _backupMessage = MutableStateFlow<UiText?>(null)
    val backupMessage: StateFlow<UiText?> = _backupMessage.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _connectionTestResult = MutableStateFlow<UiText?>(null)
    val connectionTestResult: StateFlow<UiText?> = _connectionTestResult.asStateFlow()

    private val _isConnectionSuccess = MutableStateFlow<Boolean?>(null)
    val isConnectionSuccess: StateFlow<Boolean?> = _isConnectionSuccess.asStateFlow()

    private val _isSyncingNextcloud = MutableStateFlow(false)
    val isSyncingNextcloud: StateFlow<Boolean> = _isSyncingNextcloud.asStateFlow()

    private val _nextcloudSyncMessage = MutableStateFlow<UiText?>(null)
    val nextcloudSyncMessage: StateFlow<UiText?> = _nextcloudSyncMessage.asStateFlow()

    /** Olvida la cuenta de sincronización guardada en este dispositivo. */
    fun disconnectNextcloud() {
        cancelNextcloudLogin()
        dismissDiagnostics()
        viewModelScope.launch {
            preferencesManager.setNextcloudConfig("", "", "")
            _connectionTestResult.value = null
            _isConnectionSuccess.value = null
            _nextcloudSyncMessage.value = null
        }
    }

    /**
     * Comprueba las credenciales y, si valen, guarda la cuenta (con la dirección ya limpia) y
     * sincroniza por primera vez.
     */
    fun connectNextcloud(kind: ServerKind, serverUrl: String, username: String, appPassword: String) {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestResult.value = UiText.Res(R.string.msg_nextcloud_testing)
            _isConnectionSuccess.value = null

            val url = ServerUrl.normalize(kind, serverUrl)
            val result = nextcloudSyncManager.testConnection(url, username, appPassword, kind)
            result.onSuccess {
                _connectionTestResult.value = UiText.Res(R.string.msg_nextcloud_connected, username.trim())
                _isConnectionSuccess.value = true
                preferencesManager.setNextcloudConfig(url, username, appPassword, kind.key)
                cancelNextcloudLogin()
                dismissDiagnostics()
                nextcloudSyncManager.triggerSyncIfConfigured(debounceMs = 500L)
            }.onFailure { err ->
                _connectionTestResult.value = err.asUiText(R.string.msg_nextcloud_connect_error)
                _isConnectionSuccess.value = false
            }
            _isTestingConnection.value = false
        }
    }

    // --- Inicio de sesión de Nextcloud en el navegador (Login Flow v2) ---

    private val _loginFlow = MutableStateFlow<LoginFlowState>(LoginFlowState.Idle)
    val loginFlow: StateFlow<LoginFlowState> = _loginFlow.asStateFlow()
    private var loginFlowJob: Job? = null

    /**
     * Pide al servidor una sesión de inicio, abre el navegador con [openBrowser] y espera a que
     * el usuario autorice la app. El resultado (usuario y contraseña de aplicación) llega en [loginFlow].
     */
    fun startNextcloudLogin(serverUrl: String, openBrowser: (String) -> Unit) {
        loginFlowJob?.cancel()
        val typed = ServerUrl.normalizeNextcloud(serverUrl)
        if (ServerUrl.host(typed).isNullOrBlank()) {
            _loginFlow.value = LoginFlowState.Error(UiText.Res(R.string.nc_error_missing_fields))
            return
        }
        if (!ServerUrl.isAllowed(typed)) {
            _loginFlow.value = LoginFlowState.Error(UiText.Res(R.string.nc_error_https))
            return
        }
        loginFlowJob = viewModelScope.launch {
            _loginFlow.value = LoginFlowState.Starting
            try {
                val flow = NextcloudLoginFlow(nextcloudSyncManager.syncHttpClient())
                val session = flow.start(typed)
                _loginFlow.value = LoginFlowState.Waiting(session.loginUrl)
                openBrowser(session.loginUrl)
                val result = flow.poll(session)
                // Se usa la dirección que devuelve el servidor (puede diferir de la escrita).
                _loginFlow.value = LoginFlowState.Done(ServerUrl.normalizeNextcloud(result.server), result.loginName, result.appPassword)
            } catch (e: CancellationException) {
                throw e
            } catch (_: NextcloudLoginFlow.NotSupportedException) {
                _loginFlow.value = LoginFlowState.Error(UiText.Res(R.string.login_flow_not_supported))
            } catch (_: NextcloudLoginFlow.InsecureException) {
                _loginFlow.value = LoginFlowState.Error(UiText.Res(R.string.login_flow_insecure))
            } catch (_: java.util.concurrent.TimeoutException) {
                _loginFlow.value = LoginFlowState.Error(UiText.Res(R.string.login_flow_expired))
            } catch (e: NextcloudLoginFlow.HttpException) {
                _loginFlow.value = LoginFlowState.Error(UiText.Res(R.string.nc_error_http, e.code))
            } catch (e: Exception) {
                _loginFlow.value = LoginFlowState.Error(e.asUiText(R.string.error_network))
            }
        }
    }

    fun cancelNextcloudLogin() {
        loginFlowJob?.cancel()
        loginFlowJob = null
        _loginFlow.value = LoginFlowState.Idle
    }

    // --- Prueba de conexión detallada y certificados propios ---

    private val _diagnostics = MutableStateFlow<DiagnosticsState>(DiagnosticsState.Idle)
    val diagnostics: StateFlow<DiagnosticsState> = _diagnostics.asStateFlow()
    private var diagnosticsJob: Job? = null

    fun runDiagnostics(kind: ServerKind, serverUrl: String, username: String, appPassword: String) {
        diagnosticsJob?.cancel()
        _connectionTestResult.value = null
        _isConnectionSuccess.value = null
        diagnosticsJob = viewModelScope.launch {
            _diagnostics.value = DiagnosticsState.Running
            val userId = try {
                nextcloudSyncManager.resolveUserId(kind, serverUrl, username, appPassword)
            } catch (_: java.io.IOException) {
                username // sin conexión: lo explica el diagnóstico
            } catch (_: IllegalArgumentException) {
                username // dirección no válida: ídem
            }
            val folder = try {
                com.ferlagod.mispodcast.sync.NextcloudSyncManager.syncFolderUrl(kind, serverUrl, userId)
            } catch (_: IllegalArgumentException) {
                ServerUrl.normalize(kind, serverUrl) // dirección no válida: lo explica el primer paso
            }
            val report = ConnectionDiagnostics(nextcloudSyncManager.syncHttpClient()).run(folder, username, appPassword)
            _diagnostics.value = DiagnosticsState.Done(report)
        }
    }

    fun dismissDiagnostics() {
        diagnosticsJob?.cancel()
        _diagnostics.value = DiagnosticsState.Idle
    }

    private val trustedCertificates = TrustedCertificates(application)

    private val _trustedCerts = MutableStateFlow(trustedCertificates.infos())
    val trustedCerts: StateFlow<List<TrustedCertificates.Info>> = _trustedCerts.asStateFlow()

    private val _certMessage = MutableStateFlow<UiText?>(null)
    val certMessage: StateFlow<UiText?> = _certMessage.asStateFlow()

    fun trustCertificate(cert: java.security.cert.X509Certificate) {
        trustedCertificates.add(cert)
        _trustedCerts.value = trustedCertificates.infos()
    }

    /** Importa un certificado (PEM o DER) elegido por el usuario: el de su CA o el del servidor. */
    fun importCertificate(uri: Uri) {
        viewModelScope.launch {
            _certMessage.value = try {
                val bytes = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: throw java.io.IOException("empty")
                TrustedCertificates.parse(bytes).forEach { trustedCertificates.add(it) }
                _trustedCerts.value = trustedCertificates.infos()
                UiText.Res(R.string.cert_imported)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                UiText.Res(R.string.cert_import_failed)
            }
        }
    }

    fun removeCertificate(sha256: String) {
        trustedCertificates.remove(sha256)
        _trustedCerts.value = trustedCertificates.infos()
    }

    fun syncNextcloudNow() {
        viewModelScope.launch {
            _isSyncingNextcloud.value = true
            _nextcloudSyncMessage.value = UiText.Res(R.string.msg_nextcloud_syncing)
            val result = nextcloudSyncManager.syncNow()
            result.onSuccess { msg ->
                _nextcloudSyncMessage.value = when (msg) {
                    com.ferlagod.mispodcast.sync.NextcloudSyncManager.MSG_ALREADY_RUNNING -> UiText.Res(R.string.msg_nextcloud_sync_running)
                    com.ferlagod.mispodcast.sync.NextcloudSyncManager.MSG_NOT_CONFIGURED -> UiText.Res(R.string.msg_nextcloud_not_configured)
                    else -> UiText.Res(R.string.msg_nextcloud_synced)
                }
            }.onFailure { err ->
                _nextcloudSyncMessage.value = err.asUiText(R.string.msg_nextcloud_sync_error)
            }
            _isSyncingNextcloud.value = false
        }
    }

    fun clearConnectionTestResult() {
        _connectionTestResult.value = null
        _isConnectionSuccess.value = null
    }

    fun setLanguageCode(languageCode: String) {
        viewModelScope.launch {
            preferencesManager.setLanguageCode(languageCode)
            com.ferlagod.mispodcast.util.LanguageManager.applyLanguage(languageCode)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setUseDynamicColor(enabled) }
    }

    fun setSkipForwardSeconds(seconds: Int) {
        viewModelScope.launch { preferencesManager.setSkipForwardSeconds(seconds) }
    }

    fun setSkipBackwardSeconds(seconds: Int) {
        viewModelScope.launch { preferencesManager.setSkipBackwardSeconds(seconds) }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch { preferencesManager.setDefaultPlaybackSpeed(speed) }
    }

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setSkipSilence(enabled) }
    }

    fun setVoiceBoostEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setVoiceBoostEnabled(enabled) }
    }

    fun setVoiceBoostGainMb(gainMb: Int) {
        viewModelScope.launch { preferencesManager.setVoiceBoostGainMb(gainMb) }
    }

    fun setMonoAudioEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setMonoAudioEnabled(enabled) }
    }

    fun setNavigationPromptBehavior(behavior: com.ferlagod.mispodcast.data.preferences.NavigationPromptBehavior) {
        viewModelScope.launch { preferencesManager.setNavigationPromptBehavior(behavior) }
    }

    fun setSmartRewindEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setSmartRewindEnabled(enabled) }
    }

    fun setAutoDownloadNewEpisodes(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setAutoDownloadNewEpisodes(enabled) }
    }

    fun setDefaultAutoEnqueueRule(rule: String) {
        viewModelScope.launch { preferencesManager.setDefaultAutoEnqueueRule(rule) }
    }

    fun setDownloadOnlyOnWifi(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setDownloadOnlyOnWifi(enabled) }
    }

    fun setDownloadOnlyWhenCharging(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setDownloadOnlyWhenCharging(enabled) }
    }

    fun setCachedEpisodesLimit(limit: Int) {
        viewModelScope.launch {
            preferencesManager.setCachedEpisodesLimit(limit)
            val database = com.ferlagod.mispodcast.data.local.PodcastDatabase.getInstance(getApplication())
            com.ferlagod.mispodcast.data.download.DownloadCleaner.enforceCacheLimit(getApplication(), database.podcastDao())
        }
    }

    fun setDeleteAfterPlayed(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setDeleteAfterPlayed(enabled) }
    }

    fun setStripAudioTrackers(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setStripAudioTrackers(enabled) }
    }

    fun setShareSignature(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setShareSignature(enabled) }
    }

    fun setNewEpisodeNotifications(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setNewEpisodeNotifications(enabled) }
    }

    fun setEpisodeCheckFrequency(frequency: com.ferlagod.mispodcast.data.preferences.EpisodeCheckFrequency) {
        viewModelScope.launch {
            preferencesManager.setEpisodeCheckFrequency(frequency)
            com.ferlagod.mispodcast.worker.PodcastCheckWorker.schedulePeriodicCheck(getApplication(), frequency)
        }
    }

    fun triggerManualCheckNow() {
        com.ferlagod.mispodcast.worker.PodcastCheckWorker.scheduleImmediateCheck(getApplication())
    }

    /** Vuelve a mostrar los consejos contextuales de gestos (ver [com.ferlagod.mispodcast.ui.components.OneTimeHint]). */
    fun resetHints() {
        viewModelScope.launch { preferencesManager.resetHints() }
    }

    fun clearBackupMessage() {
        _backupMessage.value = null
    }

    // ==========================================
    // EXPORTACIÓN E IMPORTACIÓN OPML
    // ==========================================

    fun exportOpml(targetUri: Uri) {
        viewModelScope.launch {
            _isProcessingBackup.value = true
            _backupMessage.value = UiText.Res(R.string.msg_opml_generating)
            val podcasts = database.podcastDao().getSubscribedPodcastsFlow().firstOrNull() ?: emptyList()
            val result = OpmlExporter.exportOpml(getApplication(), targetUri, podcasts)
            result.onSuccess { count ->
                _backupMessage.value = UiText.Res(R.string.msg_opml_exported, count)
            }.onFailure { err ->
                _backupMessage.value = UiText.Res(R.string.msg_opml_export_error, err.asUiText())
            }
            _isProcessingBackup.value = false
        }
    }

    fun importOpml(sourceUri: Uri) {
        viewModelScope.launch {
            _isProcessingBackup.value = true
            _backupMessage.value = UiText.Res(R.string.msg_opml_reading)
            val parseResult = OpmlImporter.importOpml(getApplication(), sourceUri)
            parseResult.onSuccess { feeds ->
                if (feeds.isEmpty()) {
                    _backupMessage.value = UiText.Res(R.string.msg_opml_empty)
                    _isProcessingBackup.value = false
                    return@launch
                }

                _backupMessage.value = UiText.Res(R.string.msg_opml_importing, feeds.size)
                var importedCount = 0
                val remoteFeeds = mutableListOf<com.ferlagod.mispodcast.data.backup.OpmlPodcastFeed>()
                for (feed in feeds) {
                    val isLocalFeed = feed.xmlUrl.startsWith("antennapod_local:") ||
                            feed.xmlUrl.startsWith("local:") ||
                            feed.xmlUrl.startsWith("local://") ||
                            feed.xmlUrl.startsWith("content:") ||
                            feed.xmlUrl.startsWith("file:") ||
                            feed.xmlUrl.startsWith("/")
                    if (isLocalFeed) {
                        val cleanPath = feed.xmlUrl
                            .removePrefix("antennapod_local:")
                            .removePrefix("local://")
                            .removePrefix("local:")
                        val localEntity = PodcastEntity(
                            id = feed.xmlUrl,
                            title = feed.title.ifBlank { getApplication<Application>().getString(R.string.local_podcast_default_title) },
                            author = "Carpeta Local",
                            description = "Podcast de carpeta local importado desde OPML",
                            feedUrl = feed.xmlUrl,
                            artworkUrl = "",
                            isSubscribed = true,
                            subscribedAt = System.currentTimeMillis(),
                            lastUpdated = System.currentTimeMillis(),
                            category = "Archivos Locales",
                            link = feed.htmlUrl.orEmpty(),
                            isLocalFolder = true,
                            localFolderPath = cleanPath
                        )
                        database.podcastDao().insertPodcast(localEntity)
                        importedCount++
                    } else {
                        remoteFeeds += feed
                    }
                }
                // Los feeds remotos se descargan en paralelo (máx. 6 a la vez): con cientos de
                // suscripciones, hacerlo de uno en uno tardaba minutos
                val remoteImported = java.util.concurrent.atomic.AtomicInteger(0)
                val semaphore = kotlinx.coroutines.sync.Semaphore(6)
                kotlinx.coroutines.coroutineScope {
                    remoteFeeds.distinctBy { it.xmlUrl.trim() }.forEach { feed ->
                        launch {
                            semaphore.acquire()
                            try {
                                if (repository.subscribeToFeed(feed.xmlUrl).isSuccess) remoteImported.incrementAndGet()
                            } finally {
                                semaphore.release()
                            }
                        }
                    }
                }
                importedCount += remoteImported.get()
                _backupMessage.value = UiText.Res(R.string.msg_opml_imported, importedCount, feeds.size)
                if (importedCount > 0) {
                    nextcloudSyncManager.triggerSyncIfConfigured(debounceMs = 2500L)
                }
            }.onFailure { err ->
                _backupMessage.value = UiText.Res(R.string.msg_opml_read_error, err.asUiText())
            }
            _isProcessingBackup.value = false
        }
    }

    // ==========================================
    // EXPORTACIÓN E IMPORTACIÓN DE BASE DE DATOS
    // ==========================================

    fun exportDatabaseZip(targetUri: Uri) {
        viewModelScope.launch {
            _isProcessingBackup.value = true
            _backupMessage.value = UiText.Res(R.string.msg_db_exporting)
            val result = DatabaseBackupManager.exportDatabaseZip(getApplication(), targetUri, database)
            result.onSuccess {
                _backupMessage.value = UiText.Res(R.string.msg_db_exported)
            }.onFailure { err ->
                _backupMessage.value = UiText.Res(R.string.msg_db_export_error, err.asUiText())
            }
            _isProcessingBackup.value = false
        }
    }

    fun importDatabaseZip(sourceUri: Uri) {
        viewModelScope.launch {
            _isProcessingBackup.value = true
            _backupMessage.value = UiText.Res(R.string.msg_db_importing)
            val result = DatabaseBackupManager.importDatabase(getApplication(), sourceUri, database)
            result.onSuccess { outcome ->
                com.ferlagod.mispodcast.notification.NotificationHelper.cancelAllNotifications(getApplication())
                _backupMessage.value = outcome.message
                if (outcome.requiresRestart) {
                    // La base de datos abierta se cerró para sustituirla: reiniciar para cargar la restaurada
                    // (la sincronización se lanzará sola al arrancar de nuevo)
                    kotlinx.coroutines.delay(RESTART_DELAY_MS)
                    com.ferlagod.mispodcast.util.AppRestarter.restart(getApplication())
                    return@launch
                }
                nextcloudSyncManager.triggerSyncIfConfigured(debounceMs = 2500L)
            }.onFailure { err ->
                _backupMessage.value = UiText.Res(R.string.msg_db_import_error, err.asUiText())
            }
            _isProcessingBackup.value = false
        }
    }

    // ==========================================
    // COPIA DE SEGURIDAD AUTOMÁTICA DIARIA
    // ==========================================

    /** Activa la copia automática en la carpeta [treeUri] elegida con el selector del sistema. */
    fun enableAutoBackup(treeUri: Uri) {
        viewModelScope.launch {
            val resolver = getApplication<Application>().contentResolver
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                resolver.takePersistableUriPermission(treeUri, flags)
            } catch (e: SecurityException) {
                _backupMessage.value = UiText.Res(R.string.auto_backup_folder_error)
                return@launch
            }
            val previous = preferencesManager.userSettingsFlow.firstOrNull()?.autoBackupFolderUri.orEmpty()
            if (previous.isNotBlank() && previous != treeUri.toString()) releaseFolderPermission(previous)
            preferencesManager.setAutoBackup(treeUri.toString())
        }
    }

    fun disableAutoBackup() {
        viewModelScope.launch {
            val previous = preferencesManager.userSettingsFlow.firstOrNull()?.autoBackupFolderUri.orEmpty()
            preferencesManager.setAutoBackup(null)
            if (previous.isNotBlank()) releaseFolderPermission(previous)
        }
    }

    private fun releaseFolderPermission(uri: String) {
        try {
            getApplication<Application>().contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // El permiso ya no existía
        }
    }

    private companion object {
        /** Tiempo para leer «Copia restaurada» antes de que la app se reinicie. */
        const val RESTART_DELAY_MS = 1_800L
    }
}

/** Estado del inicio de sesión de Nextcloud en el navegador. */
sealed interface LoginFlowState {
    data object Idle : LoginFlowState
    data object Starting : LoginFlowState
    data class Waiting(val loginUrl: String) : LoginFlowState
    data class Done(val serverUrl: String, val username: String, val appPassword: String) : LoginFlowState
    data class Error(val message: UiText) : LoginFlowState
}

/** Estado de la prueba de conexión detallada. */
sealed interface DiagnosticsState {
    data object Idle : DiagnosticsState
    data object Running : DiagnosticsState
    data class Done(val report: ConnectionDiagnostics.Report) : DiagnosticsState
}
