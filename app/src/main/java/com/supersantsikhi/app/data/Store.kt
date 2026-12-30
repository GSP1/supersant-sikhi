package com.supersantsikhi.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Settings(
    val sound: Boolean = true,
    val music: Boolean = true,
    val readAloud: Boolean = false,
    val timer: Boolean = true,
)

/** One solo game: how many were right, and the points it ended with. */
data class Trophy(val seed: Int, val level: Int, val rows: Int, val points: Int, val at: Long)

/** Everything the app remembers. It stays on the phone; nothing is sent anywhere. */
class Store(context: Context) {
    private val p = context.getSharedPreferences("supersant", Context.MODE_PRIVATE)

    var settings: Settings
        get() = Settings(
            p.getBoolean("sound", true), p.getBoolean("music", true),
            p.getBoolean("aloud", false), p.getBoolean("timer", true),
        )
        set(s) = p.edit().putBoolean("sound", s.sound).putBoolean("music", s.music)
            .putBoolean("aloud", s.readAloud).putBoolean("timer", s.timer).apply()

    /** Question ids already asked, oldest first. */
    var seen: List<String>
        get() = p.getString("seen", "").orEmpty().split(',').filter { it.isNotEmpty() }
        set(v) = p.edit().putString("seen", v.joinToString(",")).apply()

    // Saved under the name they had in the first versions, so nobody loses theirs.
    var trophies: List<Trophy>
        get() = runCatching {
            val a = JSONArray(p.getString("cloths", "[]"))
            List(a.length()) { i ->
                a.getJSONObject(i).run { Trophy(getInt("s"), getInt("l"), getInt("r"), getInt("p"), getLong("t")) }
            }
        }.getOrDefault(emptyList())
        set(v) {
            val a = JSONArray()
            v.takeLast(60).forEach {
                a.put(JSONObject().put("s", it.seed).put("l", it.level).put("r", it.rows).put("p", it.points).put("t", it.at))
            }
            p.edit().putString("cloths", a.toString()).apply()
        }

    fun best(level: Int): Int = p.getInt("best$level", 0)
    fun offerBest(level: Int, points: Int): Boolean {
        if (points <= best(level)) return false
        p.edit().putInt("best$level", points).apply()
        return true
    }

    var teamNames: List<String>
        get() = p.getString("teams", "").orEmpty().split('\n').filter { it.isNotBlank() }
        set(v) = p.edit().putString("teams", v.joinToString("\n")).apply()

    fun forgetSeen() = p.edit().remove("seen").apply()
}
