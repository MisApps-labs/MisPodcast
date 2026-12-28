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

import android.util.Log
import com.ferlagod.mispodcast.sync.NextcloudSyncManager
import com.ferlagod.mispodcast.sync.ServerKind
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.runBlocking
import okhttp3.Credentials
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** El nombre de inicio de sesión (p. ej. el correo) puede no ser el ID que va en la ruta WebDAV. */
class NextcloudUserIdTests {

    private val server = MockWebServer()
    private val manager = NextcloudSyncManager(mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))
    private var ocs = MockResponse().setBody("""{"ocs":{"meta":{"status":"ok"},"data":{"id":"ana","email":"ana@ejemplo.com"}}}""")

    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>()) } returns 0
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/nube/ocs/v2.php/cloud/user") -> ocs
                    "$path/".startsWith("/nube/remote.php/dav/files/ana/") -> MockResponse().setResponseCode(207)
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        unmockkStatic(Log::class)
    }

    private fun connect(user: String) = runBlocking {
        manager.testConnection("http://localhost:${server.port}/nube", user, "clave", ServerKind.NEXTCLOUD)
    }

    @Test
    fun conectaCuandoSeEntraConElCorreo() {
        assertTrue(connect("ana@ejemplo.com").isSuccess)
        assertEquals("true", server.takeRequest().getHeader("OCS-APIRequest"))
        val propfind = server.takeRequest()
        assertEquals("/nube/remote.php/dav/files/ana", propfind.path)
        // La contraseña de aplicación solo vale con el nombre de inicio de sesión.
        assertEquals(Credentials.basic("ana@ejemplo.com", "clave"), propfind.getHeader("Authorization"))
    }

    @Test
    fun sinRespuestaOcsSeUsaElNombreDeInicioDeSesion() {
        ocs = MockResponse().setResponseCode(404)
        assertTrue(connect("ana").isSuccess)
        assertTrue(connect("ana@ejemplo.com").isFailure)
    }

    @Test
    fun respuestasInesperadas() {
        for (body in listOf("", "<html></html>", "[]", """{"ocs":{"data":[]}}""", """{"ocs":{"data":{"id":null}}}""")) {
            assertNull(NextcloudSyncManager.parseUserId(body))
        }
    }
}
