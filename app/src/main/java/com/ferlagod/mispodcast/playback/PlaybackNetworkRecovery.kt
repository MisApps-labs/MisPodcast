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

package com.ferlagod.mispodcast.playback

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Reanuda sola la reproducción en streaming tras un corte de red (túneles, zonas sin cobertura en el
 * coche…). Sin esto, cuando ExoPlayer agotaba sus reintentos el episodio se quedaba parado aunque
 * volviera la cobertura.
 *
 * - Sin red: espera a que Android avise de una red con Internet y vuelve a preparar el reproductor
 *   en la misma posición.
 * - Con red (servidor caído o lento): reintenta unas pocas veces con espera creciente.
 *
 * Solo actúa si el usuario quería que sonara ([Player.getPlayWhenReady]); todo se ejecuta en el
 * hilo principal, el de ExoPlayer.
 */
internal class PlaybackNetworkRecovery(
    context: Context,
    private val player: Player,
    private val scope: CoroutineScope
) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var retryJob: Job? = null
    private var serverRetries = 0

    /** Devuelve `true` si el error es de red y se intentará recuperar. */
    fun onPlayerError(error: PlaybackException): Boolean {
        if (error.errorCode !in NETWORK_ERROR_CODES || !player.playWhenReady) return false
        if (hasInternet()) {
            if (serverRetries >= MAX_SERVER_RETRIES) return false
            val wait = SERVER_RETRY_BASE_MS shl serverRetries
            serverRetries++
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(wait)
                retryNow()
            }
        } else {
            registerNetworkCallback()
        }
        return true
    }

    /** El reproductor vuelve a tener audio: se da el corte por superado. */
    fun onPlaybackRecovered() {
        serverRetries = 0
        reset()
    }

    /** El usuario cambió de episodio o pausó: no reanudar por nuestra cuenta. */
    fun reset() {
        retryJob?.cancel()
        retryJob = null
        unregisterNetworkCallback()
    }

    fun release() = reset()

    private fun retryNow() {
        if (player.playerError == null || !player.playWhenReady) {
            reset()
            return
        }
        player.prepare()
    }

    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                    scope.launch {
                        if (networkCallback == null) return@launch
                        unregisterNetworkCallback()
                        retryNow()
                    }
                }
            }
        }
        networkCallback = callback
        try {
            connectivity?.registerDefaultNetworkCallback(callback)
        } catch (e: RuntimeException) {
            // Límite de callbacks por app (TooManyRequestsException): reintentar sin esperar a la red
            networkCallback = null
            android.util.Log.w(TAG, "No se pudo vigilar la red: ${e.message}")
        }
    }

    private fun unregisterNetworkCallback() {
        val callback = networkCallback ?: return
        networkCallback = null
        try {
            connectivity?.unregisterNetworkCallback(callback)
        } catch (_: IllegalArgumentException) {
            // Ya estaba dado de baja
        }
    }

    private fun hasInternet(): Boolean {
        val cm = connectivity ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    companion object {
        private const val TAG = "PlaybackNetworkRecovery"
        const val MAX_SERVER_RETRIES = 4
        private const val SERVER_RETRY_BASE_MS = 3_000L

        val NETWORK_ERROR_CODES = setOf(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_TIMEOUT
        )
    }
}
