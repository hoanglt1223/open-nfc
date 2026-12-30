package com.opennfc.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Downloads a release APK and launches the system installer to self-update. */
class ApkInstaller(private val context: Context) {

    sealed interface Outcome {
        data object NeedsPermission : Outcome
        data object Installing : Outcome
        data class Failed(val message: String) : Outcome
    }

    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Downloads [url] and starts the installer, or returns [Outcome.NeedsPermission]. */
    fun downloadAndInstall(url: String, onProgress: (Int) -> Unit): Outcome {
        if (!canInstall()) return Outcome.NeedsPermission
        val apk = runCatching { download(url, onProgress) }.getOrElse { return Outcome.Failed(it.message ?: "download error") }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent); Outcome.Installing }
            .getOrElse { Outcome.Failed(it.message ?: "install error") }
    }

    /** Opens the system screen to allow installing apps from open-nfc. */
    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun download(url: String, onProgress: (Int) -> Unit): File {
        val dir = File(context.getExternalFilesDir(null), "updates").apply { mkdirs() }
        val out = File(dir, "open-nfc-update.apk")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("User-Agent", "open-nfc")
        }
        conn.connect()
        val total = conn.contentLength
        conn.inputStream.use { input ->
            out.outputStream().use { output ->
                val buf = ByteArray(16 * 1024)
                var read: Int
                var downloaded = 0L
                while (input.read(buf).also { read = it } != -1) {
                    output.write(buf, 0, read)
                    downloaded += read
                    if (total > 0) onProgress((downloaded * 100 / total).toInt())
                }
            }
        }
        return out
    }
}
