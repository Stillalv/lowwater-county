package com.lowwatercounty.game.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.SystemClock
import com.lowwatercounty.game.sim.FacilityId
import com.lowwatercounty.game.sim.GameClock
import com.lowwatercounty.game.sim.GameRules
import com.lowwatercounty.game.sim.GameState
import com.lowwatercounty.game.sim.GameStateCodec
import com.lowwatercounty.game.sim.ItemId
import com.lowwatercounty.game.sim.LocationId
import com.lowwatercounty.game.sim.ObjectiveTracker
import java.io.File

data class SaveSlotSummary(
    val slotId: Int,
    val exists: Boolean,
    val day: Int = 1,
    val minuteOfDay: Int = GameClock.DAWN_MINUTE,
    val location: LocationId = LocationId.GARAGE,
    val cash: Int = 0,
    val level: Int = 1,
    val facilitiesCount: Int = 0,
    val goalsDone: Int = 0,
    val goalsTotal: Int = 0,
    val updatedAtMs: Long = 0L,
    val migrationError: String? = null
)

sealed class SaveLoadResult {
    data class Loaded(val state: GameState, val isNewGame: Boolean, val slotId: Int = 1) : SaveLoadResult()
    data class MigrationFailed(val reason: String, val backupPath: String?, val slotId: Int = 1) : SaveLoadResult()
}

class SaveRepository(private val context: Context) {

    private val helper = SaveDbHelper(context.applicationContext)
    private val perfSamples = ArrayDeque<String>()

    fun listSaveSlots(): List<SaveSlotSummary> {
        val db = helper.readableDatabase
        val result = mutableListOf<SaveSlotSummary>()
        for (slotId in 1..MAX_SLOTS) {
            val cursor = db.query(
                TABLE_STATE,
                arrayOf(COL_SCHEMA_VERSION, COL_STATE_JSON, COL_UPDATED_AT),
                "$COL_PROFILE_ID = ?",
                arrayOf(slotId.toString()),
                null,
                null,
                null
            )
            cursor.use { c ->
                if (!c.moveToFirst()) {
                    result.add(SaveSlotSummary(slotId = slotId, exists = false))
                } else {
                    val schema = c.getInt(0)
                    val rawJson = c.getString(1)
                    val updatedAt = c.getLong(2)
                    if (schema > GameState.CURRENT_SCHEMA_VERSION) {
                        result.add(
                            SaveSlotSummary(
                                slotId = slotId,
                                exists = true,
                                updatedAtMs = updatedAt,
                                migrationError = "Schema v$schema requires app update"
                            )
                        )
                    } else {
                        try {
                            val st = migrateLegacyGearToPhysicalItems(GameStateCodec.decode(rawJson))
                            val (done, total) = ObjectiveTracker.completedCount(st)
                            result.add(
                                SaveSlotSummary(
                                    slotId = slotId,
                                    exists = true,
                                    day = st.day,
                                    minuteOfDay = st.minuteOfDay,
                                    location = st.location,
                                    cash = st.cash,
                                    level = st.level,
                                    facilitiesCount = st.facilities.size,
                                    goalsDone = done,
                                    goalsTotal = total,
                                    updatedAtMs = updatedAt
                                )
                            )
                        } catch (e: Exception) {
                            result.add(
                                SaveSlotSummary(
                                    slotId = slotId,
                                    exists = true,
                                    updatedAtMs = updatedAt,
                                    migrationError = e.message ?: "Unreadable save"
                                )
                            )
                        }
                    }
                }
            }
        }
        return result
    }

    fun findMostRecentSlot(preferredSlot: Int): SaveSlotSummary? {
        val slots = listSaveSlots()
        val preferred = slots.firstOrNull { it.slotId == preferredSlot && it.exists }
        if (preferred != null) return preferred
        return slots.filter { it.exists }.maxByOrNull { it.updatedAtMs }
    }

    fun createNewGame(slotId: Int, skipTutorial: Boolean = false): GameState {
        val safeSlot = slotId.coerceIn(1, MAX_SLOTS)
        val seed = (System.currentTimeMillis() xor (safeSlot.toLong() * 2654435761L)) and 0x7FFFFFFFL
        val fresh = GameState(
            worldSeed = if (seed == 0L) 20250412L + safeSlot else seed,
            flags = if (skipTutorial) setOf("tutorial.guide_seen") else emptySet()
        )
        commitState(fresh, "new_game_slot_$safeSlot", safeSlot)
        return fresh
    }

    fun deleteSlot(slotId: Int) {
        val safeSlot = slotId.coerceIn(1, MAX_SLOTS)
        val db = helper.writableDatabase
        db.delete(TABLE_STATE, "$COL_PROFILE_ID = ?", arrayOf(safeSlot.toString()))
    }

    fun loadState(slotId: Int = 1): SaveLoadResult {
        val safeSlot = slotId.coerceIn(1, MAX_SLOTS)
        return try {
            val db = helper.writableDatabase
            val cursor = db.query(
                TABLE_STATE,
                arrayOf(COL_SCHEMA_VERSION, COL_LAST_ACTION_ID, COL_STATE_JSON),
                "$COL_PROFILE_ID = ?",
                arrayOf(safeSlot.toString()),
                null,
                null,
                null
            )
            cursor.use { c ->
                if (!c.moveToFirst()) {
                    val fresh = GameState()
                    commitState(fresh, "init", safeSlot)
                    return SaveLoadResult.Loaded(fresh, isNewGame = true, slotId = safeSlot)
                }
                val savedSchema = c.getInt(0)
                val savedJson = c.getString(2)

                if (savedSchema > GameState.CURRENT_SCHEMA_VERSION) {
                    return SaveLoadResult.MigrationFailed(
                        reason = "Save data uses newer schema v$savedSchema than this build supports (v${GameState.CURRENT_SCHEMA_VERSION}). Update the app to open this save.",
                        backupPath = null,
                        slotId = safeSlot
                    )
                }

                if (savedSchema < GameState.CURRENT_SCHEMA_VERSION) {
                    val backupFile = createBackupCopy(savedSchema)
                    return try {
                        val migrated = migrateForward(savedJson, savedSchema)
                        validateState(migrated)
                        commitState(migrated, "migrate_v${savedSchema}_to_v${GameState.CURRENT_SCHEMA_VERSION}", safeSlot)
                        SaveLoadResult.Loaded(migrated, isNewGame = false, slotId = safeSlot)
                    } catch (e: Exception) {
                        SaveLoadResult.MigrationFailed(
                            reason = "Save migration from schema v$savedSchema failed: ${e.message}. Your original save was kept intact.",
                            backupPath = backupFile?.absolutePath,
                            slotId = safeSlot
                        )
                    }
                }

                val rawDecoded = GameStateCodec.decode(savedJson)
                val decoded = migrateLegacyGearToPhysicalItems(rawDecoded)
                validateState(decoded)
                if (decoded !== rawDecoded) {
                    commitState(decoded, "migrate_physical_gear", safeSlot)
                }
                SaveLoadResult.Loaded(decoded, isNewGame = false, slotId = safeSlot)
            }
        } catch (e: Exception) {
            SaveLoadResult.MigrationFailed(
                reason = "Could not open local save safely: ${e.message}. Original file was not reset.",
                backupPath = context.getDatabasePath(DB_NAME)?.absolutePath,
                slotId = safeSlot
            )
        }
    }

    fun commitState(state: GameState, actionTag: String, slotId: Int = 1): Long {
        val safeSlot = slotId.coerceIn(1, MAX_SLOTS)
        val t0 = SystemClock.elapsedRealtime()
        val db = helper.writableDatabase
        val encoded = GameStateCodec.encode(state)
        val now = System.currentTimeMillis()

        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put(COL_PROFILE_ID, safeSlot)
                put(COL_SCHEMA_VERSION, state.schemaVersion)
                put(COL_LAST_ACTION_ID, state.lastActionId)
                put(COL_STATE_JSON, encoded)
                put(COL_UPDATED_AT, now)
            }
            db.insertWithOnConflict(TABLE_STATE, null, cv, SQLiteDatabase.CONFLICT_REPLACE)

            val logCv = ContentValues().apply {
                put("action_id", state.lastActionId)
                put("action_tag", "s${safeSlot}_$actionTag")
                put("created_at_ms", now)
            }
            db.insertWithOnConflict(TABLE_ACTION_LOG, null, logCv, SQLiteDatabase.CONFLICT_REPLACE)
            db.execSQL(
                "DELETE FROM $TABLE_ACTION_LOG WHERE action_id < ?",
                arrayOf((state.lastActionId - 100).coerceAtLeast(0))
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        val elapsedMs = SystemClock.elapsedRealtime() - t0
        recordPerfSample("save action=#${state.lastActionId} ($actionTag) in ${elapsedMs}ms")
        return elapsedMs
    }

    fun recordPerfSample(line: String) {
        if (perfSamples.size >= 120) perfSamples.removeFirst()
        perfSamples.addLast("${System.currentTimeMillis()} | $line")
    }

    fun exportPerfLog(): File {
        val outDir = File(context.filesDir, "diagnostics").apply { mkdirs() }
        val file = File(outDir, "lowwater_perf_log.txt")
        val runtime = Runtime.getRuntime()
        val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        val header = buildString {
            appendLine("Lowwater County Local Diagnostics (Opt-In)")
            appendLine("Java Heap Used: ${usedMb} MB")
            appendLine("Entries: ${perfSamples.size}")
            appendLine("---")
            perfSamples.forEach { appendLine(it) }
        }
        file.writeText(header)
        return file
    }

    private fun createBackupCopy(oldSchema: Int): File? {
        val dbFile = context.getDatabasePath(DB_NAME)
        if (!dbFile.exists()) return null
        val backupDir = File(context.filesDir, "save_backups").apply { mkdirs() }
        val backup = File(backupDir, "lowwater_backup_v${oldSchema}_${System.currentTimeMillis()}.db")
        dbFile.copyTo(backup, overwrite = true)
        return backup
    }

    private fun migrateForward(rawJson: String, fromSchema: Int): GameState {
        // Future schema upgrades transform rawJson step-by-step inside a transaction.
        var state = GameStateCodec.decode(rawJson)
        if (fromSchema < GameState.CURRENT_SCHEMA_VERSION) {
            state = state.copy(schemaVersion = GameState.CURRENT_SCHEMA_VERSION)
        }
        return migrateLegacyGearToPhysicalItems(state)
    }

    private fun validateState(state: GameState) {
        require(state.day >= 1) { "Invalid day: ${state.day}" }
        require(state.minuteOfDay in 0 until 1440) { "Invalid minuteOfDay: ${state.minuteOfDay}" }
        require(state.cash >= 0) { "Negative cash balance: ${state.cash}" }
        require(state.health in 0..GameState.MAX_HEALTH) { "Invalid health: ${state.health}" }
        require(state.stamina in 0..GameState.MAX_STAMINA) { "Invalid stamina: ${state.stamina}" }
        require(state.hunger in 0..GameState.MAX_HUNGER) { "Invalid hunger: ${state.hunger}" }
        require(state.water in 0..GameState.MAX_WATER) { "Invalid water: ${state.water}" }
        require(state.pack.values.all { it >= 0 }) { "Negative pack quantity" }
        require(state.stash.values.all { it >= 0 }) { "Negative stash quantity" }
    }

    fun close() {
        helper.close()
    }

    private class SaveDbHelper(context: Context) :
        SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_STATE (
                    $COL_PROFILE_ID INTEGER PRIMARY KEY,
                    $COL_SCHEMA_VERSION INTEGER NOT NULL,
                    $COL_LAST_ACTION_ID INTEGER NOT NULL,
                    $COL_STATE_JSON TEXT NOT NULL,
                    $COL_UPDATED_AT INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_ACTION_LOG (
                    action_id INTEGER PRIMARY KEY,
                    action_tag TEXT NOT NULL,
                    created_at_ms INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Schema migrations are handled explicitly by SaveRepository with pre-migration backup.
        }
    }

    companion object {
        const val MAX_SLOTS = 3
        private const val DB_NAME = "lowwater_county.db"
        private const val DB_VERSION = 1
        private const val TABLE_STATE = "profile_state"
        private const val TABLE_ACTION_LOG = "action_log"
        private const val COL_PROFILE_ID = "profile_id"
        private const val COL_SCHEMA_VERSION = "schema_version"
        private const val COL_LAST_ACTION_ID = "last_action_id"
        private const val COL_STATE_JSON = "state_json"
        private const val COL_UPDATED_AT = "updated_at_ms"

        /**
         * Lossless migration for saves created prior to v2.6.0 where tools lived in craftedTools:
         * moves each previously crafted tool physically into Pack (if fits) or Stash and keeps its Blueprint unlocked!
         */
        internal fun migrateLegacyGearToPhysicalItems(state: GameState): GameState {
            var temp = state
            // Migrate legacy FIELD_CART garage facility smoothly into physical Wooden Hand Cart in Ride slot!
            if (FacilityId.FIELD_CART in temp.facilities && temp.equippedRide == null) {
                temp = temp.copy(equippedRide = ItemId.WOODEN_HAND_CART)
            }
            if (temp.craftedTools.isEmpty()) return temp
            val newPack = temp.pack.toMutableMap()
            val newStash = temp.stash.toMutableMap()
            val oldCrafted = temp.craftedTools
            temp = temp.copy(craftedTools = emptySet(), unlockedBlueprints = temp.unlockedBlueprints + oldCrafted)
            for (tool in oldCrafted) {
                if ((newPack[tool] ?: 0) > 0 || (newStash[tool] ?: 0) > 0) continue
                if (tool == ItemId.SNARE_TRAP && (temp.snareSetDay > 0 || temp.snareReady)) continue
                if (GameRules.canFitInPack(temp, tool, 1)) {
                    newPack[tool] = (newPack[tool] ?: 0) + 1
                    temp = temp.copy(pack = newPack)
                } else {
                    newStash[tool] = (newStash[tool] ?: 0) + 1
                    temp = temp.copy(stash = newStash)
                }
            }
            return temp.copy(pack = newPack, stash = newStash)
        }
    }
}
