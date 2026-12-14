package com.deseneplay.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Builds a real version-3 database from the exported `3.json`, opens it through
 * the real `DesenePlayDatabase` at version 4, and checks that the real
 * `MIGRATION_3_4` kept the profile and matches the exported `4.json` schema.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProfileMigrationTest {

    private val databaseName = "profile-migration-test.db"
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(databaseName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun `a version 3 profile keeps its name avatar and kids flag in version 4`() {
        createVersion3Database()

        val room = Room.databaseBuilder(context, DesenePlayDatabase::class.java, databaseName)
            .addMigrations(DesenePlayDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        try {
            val profile = runBlocking { room.profileDao().profiles() }.single()
            assertEquals("Ana", profile.name)
            assertEquals(4, profile.avatarIndex)
            assertTrue(profile.kids)

            val db = room.openHelper.writableDatabase
            assertEquals(fieldsOf(4, "profiles"), columnsOf(db, "profiles"))
            assertFalse(tableExists(db, "accounts"))
        } finally {
            room.close()
        }
    }

    private fun createVersion3Database() {
        val callback = object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                entities(3).forEach { entity -> db.execSQL(entity.createSql) }
                entities(3).flatMap { it.indices }.forEach { db.execSQL(it) }

                db.execSQL(
                    "INSERT INTO `accounts` " +
                        "(`email`, `display_name`, `password_hash`, `password_salt`, `created_at`) " +
                        "VALUES ('ana@exemplu.ro', 'Ana', 'hash', 'salt', 1234)",
                )
                db.execSQL(
                    "INSERT INTO `profiles` " +
                        "(`id`, `account_email`, `name`, `avatar_index`, `kids`, `created_at`) " +
                        "VALUES ('profile-1', 'ana@exemplu.ro', 'Ana', 4, 1, 1234)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `room_master_table` " +
                        "(id INTEGER PRIMARY KEY, identity_hash TEXT)",
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO `room_master_table` (id, identity_hash) " +
                        "VALUES (42, '${identityHash(3)}')",
                )
            }

            override fun onUpgrade(
                db: SupportSQLiteDatabase,
                oldVersion: Int,
                newVersion: Int,
            ) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(databaseName)
                .callback(callback)
                .build(),
        )
        try {
            helper.writableDatabase
        } finally {
            helper.close()
        }
    }

    private fun columnsOf(db: SupportSQLiteDatabase, table: String): List<String> {
        val columns = mutableListOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            while (cursor.moveToNext()) {
                columns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
            }
        }
        return columns
    }

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(table),
        ).use { cursor -> cursor.moveToFirst() }

    private fun fieldsOf(version: Int, table: String): List<String> =
        entities(version).first { it.tableName == table }.fields

    private fun identityHash(version: Int): String =
        schema(version)["identityHash"]!!.jsonPrimitive.content

    private data class SchemaEntity(
        val tableName: String,
        val createSql: String,
        val fields: List<String>,
        val indices: List<String>,
    )

    private fun entities(version: Int): List<SchemaEntity> {
        val database = schema(version)
        return database["entities"]!!.jsonArray.map { element ->
            val entity = element.jsonObject
            val table = entity["tableName"]!!.jsonPrimitive.content
            SchemaEntity(
                tableName = table,
                createSql = entity["createSql"]!!.jsonPrimitive.content
                    .replace("\${TABLE_NAME}", table),
                fields = entity["fields"]!!.jsonArray.map {
                    it.jsonObject["columnName"]!!.jsonPrimitive.content
                },
                indices = entity["indices"]?.jsonArray.orEmpty().map {
                    it.jsonObject["createSql"]!!.jsonPrimitive.content
                        .replace("\${TABLE_NAME}", table)
                },
            )
        }
    }

    private fun schema(version: Int): JsonObject {
        val path = "/com.deseneplay.data.local.DesenePlayDatabase/$version.json"
        val text = checkNotNull(javaClass.getResource(path)) {
            "Missing exported Room schema at $path"
        }.readText()
        return Json.parseToJsonElement(text).jsonObject["database"]!!.jsonObject
    }
}
