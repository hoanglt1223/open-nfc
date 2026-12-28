package com.opennfc.io

enum class DumpFormat(val extension: String, val mime: String, val label: String) {
    JSON("json", "application/json", "JSON (full)"),
    MCT("mct", "text/plain", "MCT (.mct)"),
    BIN("bin", "application/octet-stream", "Raw binary (.bin)");

    companion object {
        fun fromExtension(ext: String): DumpFormat? =
            entries.firstOrNull { it.extension.equals(ext.removePrefix("."), ignoreCase = true) }
    }
}
