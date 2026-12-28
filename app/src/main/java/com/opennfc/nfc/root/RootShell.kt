package com.opennfc.nfc.root

import java.io.BufferedReader

/** Thin wrapper around `su` for the experimental root module. */
object RootShell {

    data class Exec(val exitCode: Int, val stdout: String, val stderr: String) {
        val ok: Boolean get() = exitCode == 0
    }

    fun isAvailable(): Boolean = runCatching { run("id").stdout.contains("uid=0") }.getOrDefault(false)

    fun run(vararg commands: String): Exec {
        val process = ProcessBuilder("su", "-c", commands.joinToString(" && "))
            .redirectErrorStream(false)
            .start()
        val out = process.inputStream.bufferedReader().useReadText()
        val err = process.errorStream.bufferedReader().useReadText()
        val code = process.waitFor()
        return Exec(code, out.trim(), err.trim())
    }

    private fun BufferedReader.useReadText(): String = use { it.readText() }
}
