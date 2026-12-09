package io.github.sevgjan.musicbox

import kotlinx.serialization.Serializable

/**
 * A paper strip for a 15-note music box. Each row is an eighth note; a hole at (row, note) plucks
 * that tine when the row reaches the comb. Notes run 0..14: two octaves of C major from C4 to C6.
 */
@Serializable
data class Strip(
    val id: Long,
    val name: String,
    val rows: Int = 48,
    /** Rows per bar, for the darker bar lines: 6 for 3/4, 8 for 4/4. */
    val bar: Int = 6,
    val holes: List<Int> = emptyList(),
) {
    fun has(row: Int, note: Int): Boolean = cell(row, note) in holes

    fun toggle(row: Int, note: Int): Strip {
        val c = cell(row, note)
        return copy(holes = if (c in holes) holes - c else (holes + c).sorted())
    }

    fun notesAt(row: Int): List<Int> {
        val r = wrap(row)
        return holes.filter { it / NOTES == r }.map { it % NOTES }
    }

    fun wrap(row: Int): Int = ((row % rows) + rows) % rows

    private fun cell(row: Int, note: Int): Int = wrap(row) * NOTES + note

    companion object {
        const val NOTES = 15
        private val SCALE = intArrayOf(0, 2, 4, 5, 7, 9, 11)

        /** MIDI note of comb tine [note] (0 = C4). */
        fun midi(note: Int): Int = 60 + (note / 7) * 12 + SCALE[note % 7]

        fun name(note: Int): String = "CDEFGAB"[note % 7] + (4 + note / 7).toString()
    }
}

/** The strips that come with the tool: one original waltz and two public-domain melodies. */
object Tunes {
    // Comb indices: C4 0, D4 1, E4 2, F4 3, G4 4, A4 5, B4 6, C5 7, D5 8, E5 9, F5 10, G5 11, A5 12, B5 13, C6 14.

    fun lullaby(id: Long) = Strip(
        id, "Lullaby", rows = 48, bar = 6,
        holes = cells(
            0 to 0, 0 to 9, 2 to 11, 4 to 9, 5 to 8, 6 to 4, 6 to 7, 8 to 9, 10 to 8,
            12 to 3, 12 to 10, 14 to 12, 16 to 10, 17 to 9, 18 to 4, 18 to 8, 20 to 11, 22 to 8,
            24 to 0, 24 to 9, 26 to 11, 28 to 14, 29 to 13, 30 to 5, 30 to 12, 32 to 11, 34 to 9,
            36 to 3, 36 to 10, 37 to 9, 38 to 8, 40 to 6, 42 to 0, 42 to 2, 42 to 4, 42 to 7,
        ),
    )

    /** Beethoven's Ode to Joy, in C. */
    fun ode(id: Long) = melody(
        id, "Ode to Joy", bar = 8,
        notes = listOf(
            9 to 2, 9 to 2, 10 to 2, 11 to 2, 11 to 2, 10 to 2, 9 to 2, 8 to 2,
            7 to 2, 7 to 2, 8 to 2, 9 to 2, 9 to 3, 8 to 1, 8 to 4,
            9 to 2, 9 to 2, 10 to 2, 11 to 2, 11 to 2, 10 to 2, 9 to 2, 8 to 2,
            7 to 2, 7 to 2, 8 to 2, 9 to 2, 8 to 3, 7 to 1, 7 to 4,
        ),
        bass = listOf(0, 4, 0, 4, 0, 4, 0, 0),
    )

    /** The traditional Twinkle, Twinkle tune. */
    fun twinkle(id: Long) = melody(
        id, "Twinkle", bar = 8,
        notes = listOf(
            7 to 2, 7 to 2, 11 to 2, 11 to 2, 12 to 2, 12 to 2, 11 to 4,
            10 to 2, 10 to 2, 9 to 2, 9 to 2, 8 to 2, 8 to 2, 7 to 4,
            11 to 2, 11 to 2, 10 to 2, 10 to 2, 9 to 2, 9 to 2, 8 to 4,
            11 to 2, 11 to 2, 10 to 2, 10 to 2, 9 to 2, 9 to 2, 8 to 4,
            7 to 2, 7 to 2, 11 to 2, 11 to 2, 12 to 2, 12 to 2, 11 to 4,
            10 to 2, 10 to 2, 9 to 2, 9 to 2, 8 to 2, 8 to 2, 7 to 4,
        ),
        bass = listOf(0, 3, 3, 4, 0, 4, 0, 4, 0, 3, 3, 0),
    )

    fun all(): List<Strip> = listOf(lullaby(1), ode(2), twinkle(3))

    private fun melody(id: Long, name: String, bar: Int, notes: List<Pair<Int, Int>>, bass: List<Int>): Strip {
        val holes = mutableListOf<Pair<Int, Int>>()
        var row = 0
        for ((note, len) in notes) { holes += row to note; row += len }
        bass.forEachIndexed { i, n -> holes += i * bar to n }
        val rows = ((row + bar - 1) / bar) * bar
        return Strip(id, name, rows = rows, bar = bar, holes = cells(*holes.toTypedArray()))
    }

    private fun cells(vararg rn: Pair<Int, Int>): List<Int> = rn.map { (r, n) -> r * Strip.NOTES + n }.distinct().sorted()
}

/** Tempo of a hand-cranked strip, from the times of recent forward detents. */
object Tempo {
    /** Quarter notes per minute, given eighth-note row steps at [times] (ms), or null if too few. */
    fun bpm(times: List<Long>, now: Long, windowMs: Long = 1500): Int? {
        val recent = times.filter { now - it <= windowMs }
        if (recent.size < 3) return null
        val span = (recent.last() - recent.first()).coerceAtLeast(1)
        val rowsPerSecond = (recent.size - 1) * 1000.0 / span
        return (rowsPerSecond / 2 * 60).toInt()
    }
}
