package com.gonzalowebdev.dcrecorder

private val OUT = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
private val IDX = mapOf(
    "C" to 0, "C#" to 1, "Db" to 1, "D" to 2, "D#" to 3, "Eb" to 3, "E" to 4, "F" to 5,
    "F#" to 6, "Gb" to 6, "G" to 7, "G#" to 8, "Ab" to 8, "A" to 9, "A#" to 10, "Bb" to 10, "B" to 11
)
private val CHORD = Regex(
    "(?<![A-Za-z0-9#])([A-G])([#b]?)((?:maj|min|dim|aug|sus|add|m|M|[0-9]|\\+|°|ø|-|\\(|\\)|b|#)*)(?:/([A-G])([#b]?))?(?![A-Za-z])"
)

private fun shiftNote(n: String, semis: Int): String {
    val i = IDX[n] ?: return n
    val j = ((i + semis) % 12 + 12) % 12
    var name = OUT[j]
    if (n.endsWith("b") && (name == "C#" || name == "F#")) name = if (name == "C#") "Db" else "Gb"
    return name
}

/** Transpone todos los acordes reconocibles del texto la cantidad de semitonos indicada. */
fun transposeChordText(text: String, semis: Int): String {
    if (semis == 0 || text.isBlank()) return text
    return CHORD.replace(text) { m ->
        val root = m.groupValues[1] + m.groupValues[2]
        val suffix = m.groupValues[3]
        val bass = m.groupValues[4] + m.groupValues[5]
        shiftNote(root, semis) + suffix + (if (bass.isNotEmpty()) "/" + shiftNote(bass, semis) else "")
    }
}
