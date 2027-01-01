package com.example.security

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ApkExportResult(
    val fileCount: Int,
    val totalApkBytes: Long,
    val baseApkSha256: String,
    val versionName: String,
)

/**
 * Exports the currently installed QryptWeb browser APK (and any split APKs) along with
 * a SHA-256 verification manifest directly into a standard .zip archive via Storage Access Framework.
 */
object ApkZipExporter {

    suspend fun exportToZipUri(
        context: Context,
        destinationUri: Uri,
    ): Result<ApkExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(context.packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(context.packageName, 0)
            }
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            val versionName = pkgInfo.versionName ?: "1.0"

            val apkFiles = buildList {
                appInfo.sourceDir?.let { path ->
                    val file = File(path)
                    if (file.exists() && file.canRead()) {
                        add("QryptWeb-v$versionName-base.apk" to file)
                    }
                }
                appInfo.splitSourceDirs?.forEachIndexed { index, splitPath ->
                    val file = File(splitPath)
                    if (file.exists() && file.canRead()) {
                        add("QryptWeb-v$versionName-split-${index + 1}-${file.name}" to file)
                    }
                }
            }

            require(apkFiles.isNotEmpty()) { "Installed APK file could not be read from device." }

            val outputStream = context.contentResolver.openOutputStream(destinationUri)
                ?: error("Unable to open destination zip file for writing.")

            var totalBytes = 0L
            var baseSha256 = ""
            val checksumReport = StringBuilder()
            checksumReport.appendLine("QryptWeb Browser APK Archive")
            checksumReport.appendLine("Package: ${context.packageName}")
            checksumReport.appendLine("Version: $versionName")
            checksumReport.appendLine("Files:")

            outputStream.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zipOut ->
                    val buffer = ByteArray(32 * 1024)
                    apkFiles.forEachIndexed { index, (entryName, file) ->
                        val digest = MessageDigest.getInstance("SHA-256")
                        zipOut.putNextEntry(ZipEntry(entryName))
                        FileInputStream(file).use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                zipOut.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                totalBytes += read
                            }
                        }
                        zipOut.closeEntry()

                        val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
                        if (index == 0) baseSha256 = shaHex
                        checksumReport.appendLine("- $entryName (${file.length()} bytes) SHA-256: $shaHex")
                    }

                    zipOut.putNextEntry(ZipEntry("SHA256SUMS.txt"))
                    zipOut.write(checksumReport.toString().toByteArray(Charsets.UTF_8))
                    zipOut.closeEntry()
                }
            }

            ApkExportResult(
                fileCount = apkFiles.size,
                totalApkBytes = totalBytes,
                baseApkSha256 = baseSha256,
                versionName = versionName,
            )
        }
    }
}
