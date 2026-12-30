package com.supersantsikhi.app.art

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Counted-thread embroidery, drawn stitch by stitch.
 * tv/phulkari.js is the same algorithm in JavaScript: change both together.
 */
object Phulkari {
    const val T = 16
    private const val MOTIFS = 7

    /** Marigold, cotton white, rani pink, leaf green, kesri, sky. */
    val THREADS = intArrayOf(
        0xFFF7A81B.toInt(), 0xFFFFF6E6.toInt(), 0xFFDB2469.toInt(),
        0xFF9CBF3B.toInt(), 0xFFF06A1D.toInt(), 0xFF4FB3BF.toInt(),
    )

    data class Row(val motif: Int, val colours: List<Int>)

    class Rng(seed: Int) {
        private var a = seed
        fun next(): Double {
            a += 0x6D2B79F5
            var t = (a xor (a ushr 15)) * (1 or a)
            t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
            return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
        }
    }

    /** 0 = bare cloth, else colour slot (1..3) * 2 + direction (0 across, 1 up-down). */
    fun cell(motif: Int, x: Int, y: Int): Int {
        val dx = x - 7.5; val dy = y - 7.5
        val ax = abs(dx); val ay = abs(dy); val m = ax + ay
        val side = if (ax > ay) 0 else 1
        val quad = if (dx * dy > 0) 0 else 1
        return when (motif) {
            0 -> when {
                m > 8 -> 0
                ax < 1 || ay < 1 -> if (m < 2) 6 else 0
                quad == 1 -> 5
                else -> 2
            }
            1 -> if (m > 8) { if (m > 13) 4 + quad else 0 } else (if (m < 2) 6 else if (m < 5) 4 else 2) + quad
            2 -> {
                val lo = min(ax, ay); val hi = max(ax, ay)
                when {
                    m < 2 -> 6
                    lo > 0.6 && hi < 7 && hi - lo > 0.4 && hi - lo < 3.2 && m > 3 -> 2 + side
                    lo < 1 && hi > 5 -> 4 + side
                    else -> 0
                }
            }
            3 -> {
                val left = x < 8
                val w = (y + if (left) x else 15 - x) % 9
                if (w < 3) 2 + (if (left) 0 else 1) else if (w < 5) 4 + (if (left) 1 else 0) else if (w == 6) 6 else 0
            }
            4 -> {
                val sx = (x % 8) - 3.5; val sy = (y % 8) - 3.5
                if (abs(sx) + abs(sy) > 4) 0
                else (if ((x < 8) == (y < 8)) 2 else 4) + (if (sx * sy > 0) 0 else 1)
            }
            5 -> when {
                ax < 1 -> if (y > 1) 7 else 3
                ax < 6 && y > ax - 1 && y < 14 && floor(ax + (15 - y)).toInt() % 4 < 2 -> (if (y < 5) 4 else 2) + 1
                else -> 0
            }
            else -> {
                val d = floor(y - 2 * ax).toInt()
                if (d >= 0) { if ((d / 3) % 2 == 0) (if (d < 3) 3 else 5) else if (y > 12) 7 else 0 }
                else if (d < -3 && y < 12 && (-d / 3) % 2 == 1) 4 else 0
            }
        }
    }

    /** The fifteen rows of one game's cloth. [skip] is the thread that would vanish into it (-1 for none). */
    fun rows(seed: Int, skip: Int): List<Row> {
        val r = Rng(seed)
        var last = -1
        return List(15) {
            var m = (r.next() * MOTIFS).toInt()
            if (m == last) m = (m + 1) % MOTIFS
            last = m
            val pool = (0..5).filterTo(mutableListOf()) { it != skip }
            Row(m, List(3) { pool.removeAt((r.next() * pool.size).toInt()) })
        }
    }

    private fun shade(c: Int, k: Float): Int {
        fun f(s: Int) = (((c shr s) and 255) * k).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (f(16) shl 16) or (f(8) shl 8) or f(0)
    }

    /** Stitches [count] motifs of [row] at ([ox], [oy]); [u] is the size of one cell in pixels. */
    fun band(canvas: Canvas, row: Row, ox: Float, oy: Float, u: Float, count: Int) {
        val end = count * T
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = u * 0.62f
        }
        fun at(x: Int, y: Int) = cell(row.motif, x % T, y)
        fun colour(v: Int) = shade(THREADS[row.colours[(v shr 1) - 1]], if (v and 1 == 1) 0.84f else 1f)
        for (y in 0 until T) {
            var x = 0
            while (x < end) {
                val v = at(x, y)
                if (v != 0 && v and 1 == 0) {
                    var e = x
                    while (e + 1 < end && e - x < 7 && at(e + 1, y) == v) e++
                    paint.color = colour(v)
                    canvas.drawLine(ox + (x + .35f) * u, oy + (y + .5f) * u, ox + (e + .65f) * u, oy + (y + .5f) * u, paint)
                    x = e
                }
                x++
            }
        }
        for (x in 0 until end) {
            var y = 0
            while (y < T) {
                val v = at(x, y)
                if (v != 0 && v and 1 == 1) {
                    var e = y
                    while (e + 1 < T && e - y < 7 && at(x, e + 1) == v) e++
                    paint.color = colour(v)
                    canvas.drawLine(ox + (x + .5f) * u, oy + (y + .35f) * u, ox + (x + .5f) * u, oy + (e + .65f) * u, paint)
                    y = e
                }
                y++
            }
        }
    }

    /** One motif, [px] pixels square, kept for next time. */
    fun tile(row: Row, px: Int): Bitmap = synchronized(tiles) { tiles[row to px] ?: bitmap(row, 1, px).also { tiles.put(row to px, it) } }
    private val tiles = object : LruCache<Pair<Row, Int>, Bitmap>(6 shl 20) { override fun sizeOf(key: Pair<Row, Int>, value: Bitmap) = value.byteCount }

    /** A band as a transparent bitmap, [height] pixels tall. */
    fun bitmap(row: Row, count: Int, height: Int): Bitmap {
        val u = height / T.toFloat()
        val bmp = Bitmap.createBitmap((count * T * u).roundToInt().coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        band(Canvas(bmp), row, 0f, 0f, u, count)
        return bmp
    }
}
