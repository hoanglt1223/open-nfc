package com.opennfc.model

/** A decoded NDEF record for display: a short kind label plus its human value. */
data class ParsedNdefRecord(val kind: String, val value: String)
