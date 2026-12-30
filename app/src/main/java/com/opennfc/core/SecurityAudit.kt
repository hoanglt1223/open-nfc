package com.opennfc.core

import com.opennfc.model.CardType
import com.opennfc.model.ScannedCard

/**
 * Pure, Android-free audit of a [ScannedCard]. Judges how exposed the card is from a
 * free (dictionary) read: default-key usage, how many sectors opened, and UID cloning.
 */
object SecurityAudit {
    enum class Level { GOOD, WARN, BAD }
    data class Finding(val level: Level, val message: String)
    data class Report(val findings: List<Finding>)

    /** Widely published factory/default MIFARE Classic keys (uppercase hex). */
    val WELL_KNOWN_DEFAULTS: Set<String> = setOf(
        "FFFFFFFFFFFF", "000000000000", "A0A1A2A3A4A5", "B0B1B2B3B4B5",
        "C0C1C2C3C4C5", "D0D1D2D3D4D5", "A0B0C0D0E0F0", "A1B1C1D1E1F1",
        "A0B1C2D3E4F5", "D3F7D3F7D3F7", "AABBCCDDEEFF",
    )

    fun audit(card: ScannedCard): Report {
        val findings = mutableListOf<Finding>()
        val recovered = card.sectorKeys.flatMap { listOf(it.first, it.second) }.filterNotNull()
        val total = if (card.sectorCount > 0) card.sectorCount else card.sectorKeys.size
        val openedSectors = card.sectorKeys.count { it.first != null || it.second != null }

        if (recovered.isNotEmpty()) {
            val defaults = recovered.count { it.toHex().uppercase() in WELL_KNOWN_DEFAULTS }
            findings += when {
                defaults == recovered.size ->
                    Finding(Level.BAD, "All recovered keys are well-known defaults; anyone can read this card.")
                defaults > 0 ->
                    Finding(Level.WARN, "$defaults of ${recovered.size} recovered keys are well-known defaults.")
                else ->
                    Finding(Level.GOOD, "No default keys among the recovered keys.")
            }
        }

        if (total > 0) {
            findings += when {
                openedSectors == total ->
                    Finding(Level.BAD, "Every sector ($total) opened with known keys; no custom key protects the data.")
                openedSectors == 0 ->
                    Finding(Level.GOOD, "No sector opened; the data is protected by unknown keys.")
                openedSectors * 2 >= total ->
                    Finding(Level.WARN, "$openedSectors of $total sectors opened with known keys.")
                else ->
                    Finding(Level.GOOD, "Only $openedSectors of $total sectors opened; most data stays protected.")
            }
        }

        if (card.cardType == CardType.MIFARE_CLASSIC) {
            val hasData = card.blocks.any { it != null }
            findings += if (!hasData) {
                Finding(Level.WARN, "No data readable; if a reader only checks the UID, this card is clonable to a magic card.")
            } else {
                Finding(Level.GOOD, "UID is public and clonable to a magic card; data readers should verify sector data too.")
            }
        }

        if (findings.isEmpty()) {
            findings += Finding(Level.GOOD, "No security concern detected from a free read.")
        }
        return Report(findings)
    }
}
