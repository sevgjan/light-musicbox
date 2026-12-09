package io.github.sevgjan.musicbox

/** Renders a whole strip, played once at a steady tempo, for export. */
object Render {
    fun strip(strip: Strip, rate: Int, bpm: Int, tine: (Int) -> FloatArray): FloatArray {
        val rowSamples = (rate * 60.0 / bpm / 2).toInt()
        val tail = (rate * 1.6).toInt()
        val out = FloatArray(strip.rows * rowSamples + tail)
        for (row in 0 until strip.rows) {
            for (n in strip.notesAt(row)) {
                val pcm = tine(n)
                val start = row * rowSamples
                for (i in pcm.indices) if (start + i < out.size) out[start + i] += pcm[i] * 0.8f
            }
        }
        return out
    }

    fun fileName(name: String): String =
        name.trim().replace(Regex("[^A-Za-z0-9 _-]"), "").replace(' ', '-').lowercase().ifEmpty { "strip" }
}
