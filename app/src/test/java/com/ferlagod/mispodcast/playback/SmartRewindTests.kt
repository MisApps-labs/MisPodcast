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

import org.junit.Assert.assertEquals
import org.junit.Test

class SmartRewindTests {

    @Test
    fun pausaBreveNoRebobina() {
        assertEquals(0L, SmartRewind.rewindMsFor(0L))
        assertEquals(0L, SmartRewind.rewindMsFor(59_999L))
    }

    @Test
    fun cuantoMasLargaLaPausaMasRebobina() {
        assertEquals(3_000L, SmartRewind.rewindMsFor(60_000L))
        assertEquals(5_000L, SmartRewind.rewindMsFor(10 * 60_000L))
        assertEquals(10_000L, SmartRewind.rewindMsFor(60 * 60_000L))
        assertEquals(15_000L, SmartRewind.rewindMsFor(24 * 60 * 60_000L))
    }

    @Test
    fun nuncaRebobinaAntesDelInicio() {
        assertEquals(0L, SmartRewind.resumePositionMs(2_000L, 60 * 60_000L))
        assertEquals(50_000L, SmartRewind.resumePositionMs(60_000L, 60 * 60_000L))
    }
}
