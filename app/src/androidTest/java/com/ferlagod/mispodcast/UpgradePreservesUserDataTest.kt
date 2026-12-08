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

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ferlagod.mispodcast.data.local.PodcastDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Garantiza que actualizar la app nunca borra los datos del usuario: crea una base de datos en cada
 * versión antigua con suscripciones, episodios, progreso, favoritos, cola, historial y marcadores,
 * la migra a la versión actual validando el esquema y comprueba que todo sigue intacto.
 */
@RunWith(AndroidJUnit4::class)
class UpgradePreservesUserDataTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        PodcastDatabase::class.java,
        listOf(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun actualizarDesdeLaVersionPublicadaConservaTodo() = upgradeAndCheck(fromVersion = 14)

    @Test
    fun actualizarDesdeCualquierVersionAnteriorConservaTodo() {
        for (version in 7 until PodcastDatabase.DB_VERSION) upgradeAndCheck(version)
    }

    private fun upgradeAndCheck(fromVersion: Int) {
        val name = "upgrade-from-$fromVersion"
        InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(name)

        val old = helper.createDatabase(name, fromVersion)
        val tables = tablesOf(old)
        insert(old, "podcasts", mapOf("id" to "p1", "title" to "Mi podcast", "feedUrl" to "https://ejemplo.org/feed1", "isSubscribed" to 1, "customSpeed" to 1.4))
        insert(old, "podcasts", mapOf("id" to "p2", "title" to "Otro", "feedUrl" to "https://ejemplo.org/feed2", "isSubscribed" to 1))
        insert(old, "episodes", mapOf("id" to "e1", "podcastId" to "p1", "title" to "Ep 1", "audioUrl" to "https://ejemplo.org/1.mp3", "duration" to 600_000, "currentPositionMs" to 120_000, "isFavorite" to 1))
        insert(old, "episodes", mapOf("id" to "e2", "podcastId" to "p2", "title" to "Ep 2", "audioUrl" to "https://ejemplo.org/2.mp3", "isPlayed" to 1))
        if ("queue_items" in tables) insert(old, "queue_items", mapOf("episodeId" to "e1", "position" to 0))
        val historyTable = listOf("listening_history", "history").firstOrNull { it in tables }
        historyTable?.let { insert(old, it, mapOf("episodeId" to "e2", "podcastId" to "p2")) }
        if ("bookmarks" in tables) insert(old, "bookmarks", mapOf("id" to "b1", "episodeId" to "e1", "positionMs" to 30_000))
        val before = tables.associateWith { count(old, it) }
        old.close()

        val db = helper.runMigrationsAndValidate(name, PodcastDatabase.DB_VERSION, true, *PodcastDatabase.ALL_MIGRATIONS)
        for ((table, rows) in before) {
            assertEquals("v$fromVersion: filas de $table", rows, count(db, table))
        }
        assertEquals("v$fromVersion: suscripciones", 2L, scalar(db, "SELECT COUNT(*) FROM podcasts WHERE isSubscribed = 1"))
        assertEquals("v$fromVersion: progreso", 120_000L, scalar(db, "SELECT currentPositionMs FROM episodes WHERE id = 'e1'"))
        assertEquals("v$fromVersion: favorito", 1L, scalar(db, "SELECT isFavorite FROM episodes WHERE id = 'e1'"))
        assertEquals("v$fromVersion: escuchado", 1L, scalar(db, "SELECT isPlayed FROM episodes WHERE id = 'e2'"))
        if (hasColumn(db, "podcasts", "customSpeed")) {
            db.query("SELECT customSpeed FROM podcasts WHERE id = 'p1'").use { c ->
                c.moveToFirst()
                if (!c.isNull(0)) assertEquals(1.4, c.getDouble(0), 0.001)
            }
        }
        // Columnas nuevas con sus valores por defecto
        assertEquals(0L, scalar(db, "SELECT feedErrorCount FROM podcasts WHERE id = 'p1'"))
        db.query("SELECT customSkipSilence, lastFeedError FROM podcasts WHERE id = 'p1'").use { c ->
            c.moveToFirst()
            assertEquals(true, c.isNull(0))
            assertEquals(true, c.isNull(1))
        }
        db.close()
    }

    private fun tablesOf(db: SupportSQLiteDatabase): List<String> =
        db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table')").use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }

    private fun hasColumn(db: SupportSQLiteDatabase, table: String, column: String): Boolean =
        db.query("PRAGMA table_info($table)").use { c ->
            var found = false
            while (c.moveToNext()) if (c.getString(c.getColumnIndexOrThrow("name")) == column) found = true
            found
        }

    /** Inserta una fila rellenando cualquier columna NOT NULL sin valor por defecto que exija esa versión. */
    private fun insert(db: SupportSQLiteDatabase, table: String, values: Map<String, Any?>) {
        val columns = linkedMapOf<String, Any?>()
        db.query("PRAGMA table_info($table)").use { c ->
            while (c.moveToNext()) {
                val col = c.getString(c.getColumnIndexOrThrow("name"))
                val type = c.getString(c.getColumnIndexOrThrow("type")).uppercase()
                val notNull = c.getInt(c.getColumnIndexOrThrow("notnull")) == 1
                val hasDefault = !c.isNull(c.getColumnIndexOrThrow("dflt_value"))
                val isPk = c.getInt(c.getColumnIndexOrThrow("pk")) > 0
                when {
                    col in values -> columns[col] = values[col]
                    isPk && type.contains("INT") -> Unit // autoincremental
                    notNull && !hasDefault -> columns[col] = if (type.contains("TEXT")) "" else 0
                }
            }
        }
        val names = columns.keys.joinToString(", ")
        val marks = columns.keys.joinToString(", ") { "?" }
        db.execSQL("INSERT INTO $table ($names) VALUES ($marks)", columns.values.toTypedArray())
    }

    private fun count(db: SupportSQLiteDatabase, table: String): Long = scalar(db, "SELECT COUNT(*) FROM $table")

    private fun scalar(db: SupportSQLiteDatabase, sql: String): Long =
        db.query(sql).use { c -> c.moveToFirst(); c.getLong(0) }
}
