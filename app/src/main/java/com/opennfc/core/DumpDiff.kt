package com.opennfc.core

/** Compares two block dumps and reports which bytes changed, block by block. */
object DumpDiff {

    data class BlockDiff(val block: Int, val old: ByteArray?, val new: ByteArray?, val changedBytes: List<Int>)

    data class Result(val diffs: List<BlockDiff>, val changedBlocks: Int, val changedBytes: Int) {
        val identical: Boolean get() = changedBlocks == 0
    }

    fun compare(a: List<ByteArray?>, b: List<ByteArray?>): Result {
        val n = maxOf(a.size, b.size)
        val diffs = ArrayList<BlockDiff>()
        var changedBlocks = 0
        var changedBytes = 0
        for (i in 0 until n) {
            val oa = a.getOrNull(i)
            val ob = b.getOrNull(i)
            if (oa == null && ob == null) continue
            val changed = byteDiffs(oa, ob)
            if (changed.isNotEmpty() || (oa == null) != (ob == null)) {
                diffs.add(BlockDiff(i, oa, ob, changed))
                changedBlocks++
                changedBytes += changed.size.coerceAtLeast(if (oa == null || ob == null) 16 else 0)
            }
        }
        return Result(diffs, changedBlocks, changedBytes)
    }

    private fun byteDiffs(a: ByteArray?, b: ByteArray?): List<Int> {
        if (a == null || b == null) return emptyList()
        val n = maxOf(a.size, b.size)
        return (0 until n).filter { a.getOrNull(it) != b.getOrNull(it) }
    }
}
