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

package com.ferlagod.mispodcast

import com.ferlagod.mispodcast.sync.NextcloudLoginFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NextcloudLoginFlowTests {

    @Test
    fun lasDireccionesHttpsSeConservan() {
        val url = "https://login.example.org/index.php/login/v2/flow/abc"
        assertEquals(url, NextcloudLoginFlow.secureUrl(url, "https://cloud.example.org"))
    }

    @Test
    fun httpDeUnProxyMalConfiguradoPasaAHttps() {
        assertEquals(
            "https://cloud.example.org:8443/login/v2/poll",
            NextcloudLoginFlow.secureUrl("http://cloud.example.org/login/v2/poll", "https://cloud.example.org:8443/nextcloud")
        )
        // También en la red local: si se conectó por HTTPS, no se baja a HTTP.
        assertEquals("https://nas.local/poll", NextcloudLoginFlow.secureUrl("http://nas.local/poll", "https://nas.local"))
    }

    @Test
    fun httpAOtroServidorSeRechaza() {
        for (base in listOf("https://cloud.example.org", "http://192.168.1.10")) {
            assertThrows(NextcloudLoginFlow.InsecureException::class.java) {
                NextcloudLoginFlow.secureUrl("http://otro.example.org/login/v2/poll", base)
            }
        }
    }

    @Test
    fun httpSoloSiSeEligioEnLaRedLocal() {
        val url = "http://192.168.1.10/login/v2/poll"
        assertEquals(url, NextcloudLoginFlow.secureUrl(url, "http://192.168.1.10"))
    }
}
