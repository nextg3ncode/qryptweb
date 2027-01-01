package com.example.security

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class ProjectZipExportResult(
    val totalBytes: Long,
    val fileCount: Int,
    val kotlinFileCount: Int,
    val sha256: String,
)

/**
 * Exports the bundled Kotlin Android Studio project source archive (packed at build time into
 * assets/qryptweb-kotlin-project.zip) directly to a user-chosen .zip file via SAF.
 */
object ProjectZipExporter {

    private const val ASSET_NAME = "qryptweb-kotlin-project.zip"

    suspend fun exportToZipUri(
        context: Context,
        destinationUri: Uri,
    ): Result<ProjectZipExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L

            val outStream = context.contentResolver.openOutputStream(destinationUri)
                ?: error("Unable to open destination file for project .zip export.")

            context.assets.open(ASSET_NAME).use { rawAsset ->
                BufferedInputStream(rawAsset).use { input ->
                    outStream.use { rawOut ->
                        BufferedOutputStream(rawOut).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                totalBytes += read
                            }
                            output.flush()
                        }
                    }
                }
            }

            var totalFiles = 0
            var kotlinFiles = 0
            context.assets.open(ASSET_NAME).use { rawAsset ->
                ZipInputStream(BufferedInputStream(rawAsset)).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (!entry.isDirectory) {
                            totalFiles++
                            if (entry.name.endsWith(".kt")) {
                                kotlinFiles++
                            }
                        }
                        zis.closeEntry()
                    }
                }
            }

            val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
            ProjectZipExportResult(
                totalBytes = totalBytes,
                fileCount = totalFiles,
                kotlinFileCount = kotlinFiles,
                sha256 = shaHex,
            )
        }
    }
}
