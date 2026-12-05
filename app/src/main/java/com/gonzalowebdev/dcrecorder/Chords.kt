package com.gonzalowebdev.dcrecorder

private val OUT = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
private val IDX = mapOf(
    "C" to 0, "C#" to 1, "Db" to 1, "D" to 2, "D#" to 3, "Eb" to 3, "E" to 4, "F" to 5,
    "F#" to 6, "Gb" to 6, "G" to 7, "G#" to 8, "Ab" to 8, "A" to 9, "A#" to 10, "Bb" to 10, "B" to 11
)
private const val SEPARATORS = " \t\r\n–—-|,;·→•"
private val TOKEN = Regex("([A-G])([#b]?)((?:maj|min|dim|aug|sus|add|m|M|[0-9]|\\+|°|ø|\\(|\\)|b|#)*)(?:/([A-G])([#b]?))?")

private fun shiftNote(n: String, semis: Int): String {
    val i = IDX[n] ?: return n
    val j = ((i + semis) % 12 + 12) % 12
    var name = OUT[j]
    if (n.endsWith("b") && (name == "C#" || name == "F#")) name = if (name == "C#") "Db" else "Gb"
    return name
}

private fun transposeToken(tok: String, semis: Int): String {
    val m = TOKEN.matchEntire(tok) ?: return tok
    val g = m.groupValues
    val bass = g[4] + g[5]
    return shiftNote(g[1] + g[2], semis) + g[3] + (if (bass.isNotEmpty()) "/" + shiftNote(bass, semis) else "")
}

/** Transpone cada acorde del texto la cantidad de semitonos indicada; el resto del texto queda igual. */
fun transposeChordText(text: String, semis: Int): String {
    if (semis == 0 || text.isBlank()) return text
    val sb = StringBuilder()
    var i = 0
    while (i < text.length) {
        if (text[i] in SEPARATORS) {
            sb.append(text[i]); i++
            continue
        }
        var j = i
        while (j < text.length && text[j] !in SEPARATORS) j++
        sb.append(transposeToken(text.substring(i, j), semis))
        i = j
    }
    return sb.toString()
}
