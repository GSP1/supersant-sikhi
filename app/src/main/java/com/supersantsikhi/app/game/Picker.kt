package com.supersantsikhi.app.game

import com.supersantsikhi.app.data.Question
import kotlin.random.Random

/**
 * Deals questions so that nothing comes back until nearly everything else at that level has been asked,
 * and one game stays varied: no category twice running, and one question at most from each fact table.
 */
class Picker(private val bank: List<Question>, seen: List<String>, private val random: Random = Random.Default) {
    private val seen = LinkedHashSet(seen)
    val seenIds: List<String> get() = seen.toList()

    private val dealt = HashSet<String>()
    private val groups = HashSet<String>()
    private val perCategory = HashMap<String, Int>()
    private var lastCategory: String? = null

    fun next(level: Int): Question {
        // One sitting can't use up a level in practice, but if it ever does, start the pile again.
        if (bank.none { it.level == level && it.id !in dealt }) dealt.removeAll(bank.filter { it.level == level }.mapTo(HashSet()) { it.id })
        val all = bank.filter { it.level == level && it.id !in dealt }
        if (all.none { it.id !in seen }) {
            // Everything has been asked: forget the half that was asked longest ago.
            val ids = all.mapTo(HashSet()) { it.id }
            seen.filter { it in ids }.let { old -> old.take((old.size + 1) / 2) }.forEach(seen::remove)
        }
        val fresh = all.filter { it.id !in seen }
        val rules: List<(Question) -> Boolean> = listOf(
            { (it.group == null || it.group !in groups) && it.category != lastCategory && (perCategory[it.category] ?: 0) < 4 },
            { (it.group == null || it.group !in groups) && it.category != lastCategory },
            { it.group == null || it.group !in groups },
            { true },
        )
        val pool = rules.firstNotNullOf { rule -> fresh.filter(rule).ifEmpty { null } }
        return pool.random(random).also {
            dealt += it.id
            seen += it.id
            it.group?.let(groups::add)
            lastCategory = it.category
            perCategory.merge(it.category, 1, Int::plus)
        }
    }

    /** Four options in a new order, with three wrong answers drawn from the question's larger pool. */
    fun ask(q: Question): Asked {
        val options = (q.wrong.shuffled(random).take(3) + q.answer).shuffled(random)
        return Asked(q, options, options.indexOf(q.answer))
    }
}

data class Asked(val question: Question, val options: List<String>, val correct: Int)
