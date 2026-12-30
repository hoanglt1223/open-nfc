package com.opennfc.core

/**
 * Matches a scanned tag against the saved library: same UID (case-insensitive
 * hex) and, for a same-UID card, whether the full dump is byte-identical.
 */
object CardMatcher {

    data class Candidate(val uidHex: String, val blocks: List<ByteArray?>)

    data class Match(val index: Int, val dumpIdentical: Boolean)

    /**
     * Returns the best same-UID match: a dump-identical one if any, else the
     * first UID match. dumpIdentical requires real block data on the scanned
     * side so blockless tags (plain NDEF/UID-only) are never flagged identical.
     */
    fun match(scannedUidHex: String, scannedBlocks: List<ByteArray?>, saved: List<Candidate>): Match? {
        val hasBlocks = scannedBlocks.any { it != null }
        var uidMatch: Match? = null
        saved.forEachIndexed { i, c ->
            if (!c.uidHex.equals(scannedUidHex, ignoreCase = true)) return@forEachIndexed
            val identical = hasBlocks && DumpDiff.compare(scannedBlocks, c.blocks).identical
            if (identical) return Match(i, true)
            if (uidMatch == null) uidMatch = Match(i, false)
        }
        return uidMatch
    }
}
