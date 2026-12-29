package com.supersantsikhi.app.data

import android.content.Context
import org.json.JSONArray

data class Question(
    val id: String,
    val level: Int,
    val category: String,
    val text: String,
    val answer: String,
    val wrong: List<String>,
    val fact: String,
    /** Questions made from the same fact table share a group, so one game doesn't ask several. */
    val group: String? = null,
)

object QuestionBank {
    fun load(context: Context): List<Question> =
        parse(context.assets.open("questions.json").bufferedReader().use { it.readText() })

    fun parse(json: String): List<Question> {
        val a = JSONArray(json)
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            val w = o.getJSONArray("w")
            Question(
                o.getString("id"), o.getInt("l"), o.getString("c"), o.getString("q"), o.getString("a"),
                List(w.length()) { w.getString(it) }, o.getString("f"), if (o.has("g")) o.getString("g") else null,
            )
        }
    }
}
