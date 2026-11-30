package com.ks.jaiplayer.player

/**
 * Orders file names as people expect: numbers by value, so "Episode 2" comes before
 * "Episode 10" and "S01E09" before "S01E10"; letters ignoring case.
 */
val naturalNameOrder: Comparator<String> = Comparator { a, b ->
    val ca = chunks(a)
    val cb = chunks(b)
    for (i in 0 until minOf(ca.size, cb.size)) {
        val x = ca[i]
        val y = cb[i]
        val c = if (x[0].isDigit() && y[0].isDigit()) {
            val nx = x.trimStart('0')
            val ny = y.trimStart('0')
            if (nx.length != ny.length) nx.length - ny.length else nx.compareTo(ny)
        } else {
            x.lowercase().compareTo(y.lowercase())
        }
        if (c != 0) return@Comparator c
    }
    if (ca.size != cb.size) ca.size - cb.size else a.compareTo(b)
}

private fun chunks(s: String): List<String> {
    val out = mutableListOf<String>()
    var i = 0
    while (i < s.length) {
        val digit = s[i].isDigit()
        var j = i
        while (j < s.length && s[j].isDigit() == digit) j++
        out += s.substring(i, j)
        i = j
    }
    return out.ifEmpty { listOf("") }
}
