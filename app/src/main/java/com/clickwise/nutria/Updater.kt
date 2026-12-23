package com.clickwise.nutria

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Actualización obligatoria en curso; mientras la haya no se puede usar la app. */
sealed interface Update {
    val version: Int

    /** [percent] es null si el servidor no dice cuánto ocupa. */
    data class Downloading(override val version: Int, val percent: Int?) : Update

    class Ready(override val version: Int, val file: File) : Update {
        // Vive aquí para que el instalador no vuelva a abrirse solo al girar o al cancelarlo.
        var autoInstall = true
    }

    data class Failed(override val version: Int) : Update
}

/** Versiones publicadas en las releases de GitHub. Las llamadas bloquean: hay que hacerlas fuera del hilo principal. */
class Updater(private val baseUrl: String) {
    /** La última versión publicada, o null si no se puede saber. */
    fun latestVersion(): Int? {
        if (baseUrl.isEmpty()) return null
        return try {
            val connection = open("/latest/download/version.txt")
            try {
                if (connection.responseCode != 200) return null
                val bytes = ByteArray(16)
                var size = 0
                connection.inputStream.use {
                    while (size < bytes.size) {
                        val read = it.read(bytes, size, bytes.size - size)
                        if (read < 0) break
                        size += read
                    }
                }
                String(bytes, 0, size).trim().toIntOrNull()
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            null
        }
    }

    /**
     * Deja en [target] el APK de [version]; si ya está no lo vuelve a bajar. Borra lo demás de su carpeta.
     * Para cancelar, [onProgress] lanza.
     */
    fun download(version: Int, target: File, onProgress: (percent: Int?) -> Unit) {
        val dir = target.absoluteFile.parentFile!!
        dir.mkdirs()
        dir.listFiles()?.filter { it.name != target.name }?.forEach { it.delete() }
        if (target.exists()) return
        // Temporal y renombrado: el APK nunca queda a medias.
        val temp = File(target.path + ".tmp")
        val connection = open("/download/beta-$version/nutria.apk")
        try {
            if (connection.responseCode != 200) throw IOException("Respuesta ${connection.responseCode}")
            val length = connection.contentLengthLong
            var done = 0L
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        onProgress(if (length > 0) (done * 100 / length).toInt() else null)
                    }
                }
            }
            if (length >= 0 && done != length) throw IOException("Descarga incompleta")
            if (!temp.renameTo(target)) throw IOException("No se pudo mover la descarga")
        } finally {
            connection.disconnect()
            temp.delete()
        }
    }

    private fun open(path: String) = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 10_000
    }
}
