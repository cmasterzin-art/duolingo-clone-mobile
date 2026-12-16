package br.app.lingo.domain.radio

/** Track times are measured on the encoded programme, never estimated from the number of words. */
internal data class RadioTrack(
    val durationMs: Int,
    val starts: List<Int>,
    val transcriptHash: String,
    val audioHash: String
) {
    init {
        require(starts.first() == 0 && starts.last() < durationMs)
        require(starts.zipWithNext().all { (a, b) -> a < b })
    }

    fun segmentAt(positionMs: Int): Int {
        val i = starts.binarySearch(positionMs.coerceIn(0, durationMs))
        return if (i >= 0) i else -i - 2
    }

    fun endOf(segment: Int): Int = starts.getOrNull(segment + 1) ?: durationMs

    fun seek(positionMs: Int, deltaSeconds: Int): Int =
        (positionMs + deltaSeconds * 1000L).coerceIn(0L, durationMs.toLong()).toInt()

    // One marker per half-second of actual playback. Repeating a passage cannot inflate coverage.
    private val markers = (250 until durationMs step 500).toList()
    val emptyCoverage = "0".repeat(markers.size)
    fun validCoverage(value: String) = value.length == markers.size && value.all { it == '0' || it == '1' }

    fun heardBetween(heard: String, from: Int, to: Int): String {
        if (to <= from) return heard
        var updated: CharArray? = null
        for (i in markers.indices) {
            if (markers[i] > to) break
            if (markers[i] > from && heard[i] == '0') {
                if (updated == null) updated = heard.toCharArray()
                updated[i] = '1'
            }
        }
        return updated?.concatToString() ?: heard
    }

    fun heardSegment(heard: String) = starts.indices.any { index ->
        val range = starts[index] until endOf(index)
        markers.indices.any { markers[it] in range } &&
            markers.indices.none { markers[it] in range && heard[it] != '1' }
    }

    fun percentHeard(heard: String) = if (heard.isEmpty()) 0 else heard.count { it == '1' } * 100 / heard.length

    fun heardProgramme(heard: String) = percentHeard(heard) >= 90

    // After reaching the end by skipping, return to the first unfinished passage.
    fun resumeAt(position: Int?, segment: Int, heard: String?, completed: Boolean): Int {
        val saved = position ?: starts.getOrNull(segment) ?: 0
        if (saved in 0 until durationMs) return saved
        if (completed || heard == null || !validCoverage(heard)) return 0
        val firstGap = heard.indexOf('0')
        return if (firstGap < 0) 0 else starts[segmentAt(markers[firstGap])]
    }
}

internal val RadioEpisode.track: RadioTrack get() = radioTracks.getValue(id)

internal fun radioTime(ms: Int): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
