package com.serg.mafia.data

import android.content.Context
import android.util.Log
import com.serg.mafia.crash.CrashReporter
import com.serg.mafia.model.Faction
import com.serg.mafia.model.GamePlayerRecord
import com.serg.mafia.model.GameType
import com.serg.mafia.model.GameRecord
import com.serg.mafia.model.LogEntry
import com.serg.mafia.model.Role
import com.serg.mafia.model.TimerConfig
import org.json.JSONArray
import org.json.JSONObject

/** Дані експорту/імпорту: список гравців та історія партій з протоколами. */
data class MafiaBackup(
    val roster: List<String>,
    val history: List<GameRecord>,
)

/** Інтерфейс сховища (для зручного тестування без Android Context). */
interface MafiaStore {
    fun loadRoster(): List<String>
    fun saveRoster(names: List<String>)
    fun loadHistory(): List<GameRecord>
    fun saveHistory(records: List<GameRecord>)
    fun loadTimers(): TimerConfig = TimerConfig()
    fun saveTimers(config: TimerConfig) {}
    fun loadGameType(): GameType = GameType.DEFAULT
    fun saveGameType(type: GameType) {}
}

/** Локальне сховище списку гравців, історії партій та налаштувань таймерів у SharedPreferences (JSON). */
class PrefsMafiaStore(context: Context) : MafiaStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadRoster(): List<String> {
        val raw = prefs.getString(KEY_ROSTER, null) ?: return emptyList()
        return decodeOrBackup(KEY_ROSTER, raw, "список гравців", emptyList()) { decodeRoster(it) }
    }

    override fun saveRoster(names: List<String>) {
        prefs.edit().putString(KEY_ROSTER, encodeRoster(names)).apply()
    }

    override fun loadHistory(): List<GameRecord> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        val decoded = decodeOrBackup(KEY_HISTORY, raw, "історія партій", null) { decodeHistoryDetailed(it) }
            ?: return emptyList()
        if (decoded.dropped > 0) {
            // Частину записів не прочитали: наступне збереження перезапише їх — спершу копія.
            val backupKey = backupCorrupt(KEY_HISTORY, raw)
            CrashReporter.report(
                IllegalStateException("history: ${decoded.dropped} corrupt records"),
                "loadHistory: ${decoded.dropped} пошкоджених партій пропущено, копія сирого JSON у $backupKey",
            )
        }
        return decoded.records
    }

    override fun saveHistory(records: List<GameRecord>) {
        prefs.edit().putString(KEY_HISTORY, encodeHistory(records)).apply()
    }

    override fun loadTimers(): TimerConfig {
        val raw = prefs.getString(KEY_TIMERS, null) ?: return TimerConfig()
        return decodeOrBackup(KEY_TIMERS, raw, "таймери", TimerConfig()) { decodeTimers(it) }
    }

    override fun saveTimers(config: TimerConfig) {
        prefs.edit().putString(KEY_TIMERS, encodeTimers(config)).apply()
    }

    override fun loadGameType(): GameType {
        val raw = prefs.getString(KEY_GAME_TYPE, null) ?: return GameType.DEFAULT
        return GameType.fromCode(raw) ?: run {
            Log.w(TAG, "loadGameType: невідомий тип гри «$raw» у налаштуваннях — беремо ${GameType.DEFAULT}")
            GameType.DEFAULT
        }
    }

    /**
     * Розібрати збережений JSON. Пошкоджений — НЕ мовчки порожнеча: спершу копія сирого
     * рядка в окремий ключ (наступне збереження перезапише основний), звіт у GlitchTip, і лише
     * потім [default].
     */
    private fun <T> decodeOrBackup(key: String, raw: String, what: String, default: T, decode: (String) -> T): T =
        try {
            decode(raw)
        } catch (e: Exception) {
            val backupKey = backupCorrupt(key, raw)
            CrashReporter.report(e, "$what: пошкоджений JSON у $key, копія в $backupKey, починаємо з порожнього")
            default
        }

    /** Зберегти пошкоджений рядок поруч і синхронно (commit), щоб він пережив наступний запис. */
    private fun backupCorrupt(key: String, raw: String): String {
        val backupKey = "${key}_corrupt_${System.currentTimeMillis()}"
        val ok = prefs.edit().putString(backupKey, raw).commit()
        if (!ok) Log.w(TAG, "backupCorrupt: не вдалося записати копію $key у $backupKey (${raw.length} символів)")
        return backupKey
    }

    override fun saveGameType(type: GameType) {
        prefs.edit().putString(KEY_GAME_TYPE, type.code).apply()
    }

    companion object {
        private const val TAG = "MafiaStore"
        private const val KEY_GAME_TYPE = "game_type"
        private const val PREFS_NAME = "mafia_tournament_store"
        private const val KEY_ROSTER = "roster_json"
        private const val KEY_HISTORY = "history_json"
        private const val KEY_TIMERS = "timers_json"

        fun encodeTimers(c: TimerConfig): String = JSONObject().apply {
            put("day1SpeechSeconds", c.day1SpeechSeconds)
            put("daySpeechSeconds", c.daySpeechSeconds)
            put("revoteSpeechSeconds", c.revoteSpeechSeconds)
            put("lastSpeechSeconds", c.lastSpeechSeconds)
            put("reducedFoulSeconds", c.reducedFoulSeconds)
            put("freeSeatingSeconds", c.freeSeatingSeconds)
            put("mafiaTalkSeconds", c.mafiaTalkSeconds)
            put("otherRolesSeconds", c.otherRolesSeconds)
            put("bestMoveSeconds", c.bestMoveSeconds)
            put("daySoundEnabled", c.daySoundEnabled)
            put("nightSoundEnabled", c.nightSoundEnabled)
        }.toString()

        fun decodeTimers(raw: String): TimerConfig {
            val o = JSONObject(raw)
            val d = TimerConfig()
            val mafiaTalk = if (o.has("mafiaTalkSeconds")) {
                o.optInt("mafiaTalkSeconds", d.mafiaTalkSeconds)
            } else {
                o.optInt("nightShootSeconds", o.optInt("mafiaIntroSeconds", d.mafiaTalkSeconds))
            }
            val otherRoles = if (o.has("otherRolesSeconds")) {
                o.optInt("otherRolesSeconds", d.otherRolesSeconds)
            } else {
                o.optInt("donCheckSeconds", o.optInt("sheriffCheckSeconds", d.otherRolesSeconds))
            }
            return TimerConfig(
                day1SpeechSeconds = o.optInt("day1SpeechSeconds", d.day1SpeechSeconds).coerceIn(5, 600),
                daySpeechSeconds = o.optInt("daySpeechSeconds", d.daySpeechSeconds).coerceIn(5, 600),
                revoteSpeechSeconds = o.optInt("revoteSpeechSeconds", d.revoteSpeechSeconds).coerceIn(5, 600),
                lastSpeechSeconds = o.optInt("lastSpeechSeconds", d.lastSpeechSeconds).coerceIn(5, 600),
                reducedFoulSeconds = o.optInt("reducedFoulSeconds", d.reducedFoulSeconds).coerceIn(5, 600),
                freeSeatingSeconds = o.optInt("freeSeatingSeconds", d.freeSeatingSeconds).coerceIn(5, 600),
                mafiaTalkSeconds = mafiaTalk.coerceIn(5, 600),
                otherRolesSeconds = otherRoles.coerceIn(5, 600),
                bestMoveSeconds = o.optInt("bestMoveSeconds", d.bestMoveSeconds).coerceIn(5, 600),
                daySoundEnabled = o.optBoolean("daySoundEnabled", d.daySoundEnabled),
                nightSoundEnabled = o.optBoolean("nightSoundEnabled", d.nightSoundEnabled),
            )
        }

        fun encodeBackup(roster: List<String>, history: List<GameRecord>): String {
            val root = JSONObject()
            root.put("version", 1)
            root.put("exportedAtMs", System.currentTimeMillis())
            root.put("roster", JSONArray(roster))
            val arr = JSONArray()
            history.forEach { arr.put(recordToJson(it)) }
            root.put("history", arr)
            return root.toString(2)
        }

        fun decodeBackup(raw: String): MafiaBackup {
            val trimmed = raw.trim()
            if (trimmed.startsWith("[")) {
                return MafiaBackup(roster = emptyList(), history = decodeHistory(trimmed))
            }
            val root = JSONObject(trimmed)
            val rosterArr = root.optJSONArray("roster") ?: JSONArray()
            val roster = List(rosterArr.length()) { rosterArr.optString(it) }.filter { it.isNotBlank() }
            val historyArr = root.optJSONArray("history") ?: JSONArray()
            val history = (0 until historyArr.length()).mapNotNull { i ->
                historyArr.optJSONObject(i)?.let { jsonToRecord(it, i) }
            }
            return MafiaBackup(roster = roster, history = history)
        }

        fun encodeRoster(names: List<String>): String = JSONArray(names).toString()

        fun decodeRoster(raw: String): List<String> {
            val arr = JSONArray(raw)
            return List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }

        fun encodeHistory(records: List<GameRecord>): String {
            val arr = JSONArray()
            records.forEach { arr.put(recordToJson(it)) }
            return arr.toString()
        }

        fun decodeHistory(raw: String): List<GameRecord> = decodeHistoryDetailed(raw).records

        /** Результат розбору історії: прочитані партії і скільки записів пропущено як пошкоджені. */
        class DecodedHistory(val records: List<GameRecord>, val dropped: Int)

        /** Кидає виняток, якщо сам масив не JSON; окремі биті партії рахує в [DecodedHistory.dropped]. */
        fun decodeHistoryDetailed(raw: String): DecodedHistory {
            val arr = JSONArray(raw)
            var dropped = 0
            val records = (0 until arr.length()).mapNotNull { i ->
                val record = arr.optJSONObject(i)?.let { jsonToRecord(it, i) }
                if (record == null) dropped++
                record
            }
            return DecodedHistory(records, dropped)
        }

        private fun recordToJson(r: GameRecord): JSONObject = JSONObject().apply {
            put("id", r.id)
            put("timestampMs", r.timestampMs)
            put("winner", r.winner?.name ?: JSONObject.NULL)
            put("isDraw", r.isDraw)
            put("ppkReason", r.ppkReason)
            put("isNonClassic", r.isNonClassic)
            put("bestMovePlayerName", r.bestMovePlayerName ?: JSONObject.NULL)
            put("bestMovePlayerRole", r.bestMovePlayerRole?.name ?: JSONObject.NULL)
            put("bestMoveSeats", JSONArray(r.bestMoveSeats))
            put("bestMoveBlackHits", r.bestMoveBlackHits)

            val playersArr = JSONArray()
            r.players.forEach { p ->
                playersArr.put(
                    JSONObject().apply {
                        put("seat", p.seat)
                        put("name", p.name)
                        put("role", p.role.name)
                        put("aliveAtEnd", p.aliveAtEnd)
                        put("fouls", p.fouls)
                        put("deathReasonKey", p.deathReasonKey ?: JSONObject.NULL)
                        put("deathDay", p.deathDay)
                        put("removedByFoulOrDq", p.removedByFoulOrDq)
                        put("killedFirstShootingNight", p.killedFirstShootingNight)
                        put("ppkOffender", p.ppkOffender)
                        put("judgeBonus", p.judgeBonus)
                        put("smallPenalties", p.smallPenalties)
                        put("largePenalties", p.largePenalties)
                        put("disciplinaryPenalty", p.disciplinaryPenalty)
                    },
                )
            }
            put("players", playersArr)

            val logArr = JSONArray()
            r.log.forEach { entry ->
                val argsArr = JSONArray()
                entry.args.forEach { a ->
                    when (a) {
                        is Int -> argsArr.put(JSONObject().put("t", "i").put("v", a))
                        is Double -> argsArr.put(JSONObject().put("t", "d").put("v", a))
                        else -> argsArr.put(JSONObject().put("t", "s").put("v", a.toString()))
                    }
                }
                logArr.put(JSONObject().put("k", entry.key).put("a", argsArr))
            }
            put("log", logArr)
        }

        /** Одна пошкоджена партія не валить усю історію: пропускаємо її з попередженням у лог. */
        private fun jsonToRecord(o: JSONObject, index: Int): GameRecord? = try {
            jsonToRecordStrict(o)
        } catch (e: Exception) {
            Log.w(TAG, "jsonToRecord: партія #$index (id=${o.optString("id", "?")}) пошкоджена і пропущена: ${e.javaClass.simpleName}", e)
            null
        }

        private fun jsonToRecordStrict(o: JSONObject): GameRecord = run {
            val winnerStr = if (o.isNull("winner")) null else o.optString("winner")
            val bmName = if (o.isNull("bestMovePlayerName")) null else o.optString("bestMovePlayerName")
            val bmRoleStr = if (o.isNull("bestMovePlayerRole")) null else o.optString("bestMovePlayerRole")
            val bmSeatsArr = o.optJSONArray("bestMoveSeats") ?: JSONArray()
            val bmSeats = List(bmSeatsArr.length()) { bmSeatsArr.optInt(it) }

            val pArr = o.optJSONArray("players") ?: JSONArray()
            val players = (0 until pArr.length()).mapNotNull { i ->
                val po = pArr.optJSONObject(i) ?: return@mapNotNull null
                GamePlayerRecord(
                    seat = po.getInt("seat"),
                    name = po.getString("name"),
                    role = Role.valueOf(po.getString("role")),
                    aliveAtEnd = po.optBoolean("aliveAtEnd", false),
                    fouls = po.optInt("fouls", 0),
                    deathReasonKey = if (po.isNull("deathReasonKey")) null else po.optString("deathReasonKey"),
                    deathDay = po.optInt("deathDay", 0),
                    removedByFoulOrDq = po.optBoolean("removedByFoulOrDq", false),
                    killedFirstShootingNight = po.optBoolean("killedFirstShootingNight", false),
                    ppkOffender = po.optBoolean("ppkOffender", false),
                    judgeBonus = po.optDouble("judgeBonus", 0.0),
                    smallPenalties = po.optInt("smallPenalties", 0),
                    largePenalties = po.optInt("largePenalties", 0),
                    disciplinaryPenalty = po.optDouble("disciplinaryPenalty", 0.0),
                )
            }

            val lArr = o.optJSONArray("log") ?: JSONArray()
            val log = (0 until lArr.length()).mapNotNull { i ->
                val lo = lArr.optJSONObject(i) ?: return@mapNotNull null
                val aArr = lo.optJSONArray("a") ?: JSONArray()
                val args = (0 until aArr.length()).map { j ->
                    val ao = aArr.optJSONObject(j)
                    if (ao != null) {
                        when (ao.optString("t")) {
                            "i" -> ao.optInt("v")
                            "d" -> ao.optDouble("v")
                            else -> ao.optString("v")
                        }
                    } else {
                        aArr.optString(j)
                    }
                }
                LogEntry(lo.getString("k"), args)
            }

            GameRecord(
                id = o.getString("id"),
                timestampMs = o.optLong("timestampMs", 0L),
                winner = winnerStr?.let { Faction.valueOf(it) },
                isDraw = o.optBoolean("isDraw", false),
                ppkReason = o.optBoolean("ppkReason", false),
                isNonClassic = o.optBoolean("isNonClassic", false),
                bestMovePlayerName = bmName,
                bestMovePlayerRole = bmRoleStr?.let { Role.valueOf(it) },
                bestMoveSeats = bmSeats,
                bestMoveBlackHits = o.optInt("bestMoveBlackHits", 0),
                players = players,
                log = log,
            )
        }
    }
}
