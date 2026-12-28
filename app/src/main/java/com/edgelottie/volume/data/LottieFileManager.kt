package com.edgelottie.volume.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieResult
import com.edgelottie.volume.R
import com.edgelottie.volume.data.model.LottiePreset
import com.edgelottie.volume.data.model.PresetSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream

class LottieFileManager(context: Context) {

    private val appContext = context.applicationContext
    private val presetsDir = File(appContext.filesDir, PRESETS_DIR_NAME)

    suspend fun importFromUri(uri: Uri): Result<LottiePreset> = withContext(Dispatchers.IO) {
        if (!presetsDir.exists() && !presetsDir.mkdirs()) {
            return@withContext Result.failure(IllegalStateException("Could not create storage directory."))
        }

        val displayName = queryDisplayName(uri) ?: "Custom Animation"
        val lowerName = displayName.lowercase()
        val id = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val tempFile = File(presetsDir, "$id.tmp")

        try {
            val inputStream = appContext.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to open selected file."))

            var totalBytes = 0L
            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_FILE_BYTES) {
                            throw IllegalArgumentException("File exceeds 5 MB limit.")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }

            if (totalBytes == 0L) {
                throw IllegalArgumentException("Selected file is empty.")
            }

            val header = readHeaderBytes(tempFile, 4)
            val isZip = isZipHeader(header) || lowerName.endsWith(".lottie") || lowerName.endsWith(".zip")
            val isJson = startsWithJsonObject(tempFile) || lowerName.endsWith(".json")

            if (!isZip && !isJson) {
                throw IllegalArgumentException("Unsupported file format. Please choose a .json or .lottie file.")
            }

            val extension = if (isZip) "lottie" else "json"
            val targetFile = File(presetsDir, "$id.$extension")
            val cacheKey = "edge_lottie_$id"

            val validationResult = loadFromFile(tempFile, isZip, cacheKey)
            if (validationResult.value == null) {
                val reason = validationResult.exception?.localizedMessage ?: "Invalid Lottie animation data."
                throw IllegalArgumentException("Validation failed: $reason")
            }

            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            val cleanName = displayName
                .substringBeforeLast('.')
                .trim()
                .ifBlank { "Custom Animation" }
                .take(40)

            Result.success(
                LottiePreset(
                    id = id,
                    name = cleanName,
                    source = PresetSource.CUSTOM,
                    customFilePath = targetFile.absolutePath,
                    isZip = isZip
                )
            )
        } catch (t: Throwable) {
            if (tempFile.exists()) {
                tempFile.delete()
            }
            Result.failure(t)
        }
    }

    suspend fun deleteCustomPreset(preset: LottiePreset) = withContext(Dispatchers.IO) {
        val path = preset.customFilePath ?: return@withContext
        val file = File(path)
        if (file.exists() && file.canonicalPath.startsWith(presetsDir.canonicalPath)) {
            file.delete()
        }
    }

    data class LoadedLottie(
        val composition: LottieComposition?,
        val effectivePreset: LottiePreset,
        val usedFallback: Boolean,
        val error: Throwable? = null
    )

    suspend fun loadComposition(preset: LottiePreset): LoadedLottie =
        withContext(Dispatchers.IO) {
            when (preset.source) {
                PresetSource.BUNDLED_LIQUID_BAR -> {
                    val result = LottieCompositionFactory.fromRawResSync(
                        appContext,
                        R.raw.minimal_vertical_liquid_bar,
                        preset.id
                    )
                    LoadedLottie(
                        composition = result.value,
                        effectivePreset = LottiePreset.BUNDLED_LIQUID_BAR,
                        usedFallback = false,
                        error = result.exception
                    )
                }

                PresetSource.BUNDLED_SPEAKER -> {
                    val result = LottieCompositionFactory.fromRawResSync(
                        appContext,
                        R.raw.pulsing_speaker_icon,
                        preset.id
                    )
                    LoadedLottie(
                        composition = result.value,
                        effectivePreset = LottiePreset.BUNDLED_SPEAKER,
                        usedFallback = false,
                        error = result.exception
                    )
                }

                PresetSource.CUSTOM -> {
                    val path = preset.customFilePath
                    val file = path?.let(::File)
                    if (file == null || !file.exists()) {
                        val fallback = loadDefaultFallback()
                        LoadedLottie(
                            composition = fallback.value,
                            effectivePreset = LottiePreset.BUNDLED_LIQUID_BAR,
                            usedFallback = true,
                            error = IllegalStateException("Custom animation file is missing.")
                        )
                    } else {
                        val result = loadFromFile(file, preset.isZip, "edge_lottie_${preset.id}")
                        if (result.value != null) {
                            LoadedLottie(
                                composition = result.value,
                                effectivePreset = preset,
                                usedFallback = false
                            )
                        } else {
                            val fallback = loadDefaultFallback()
                            LoadedLottie(
                                composition = fallback.value,
                                effectivePreset = LottiePreset.BUNDLED_LIQUID_BAR,
                                usedFallback = true,
                                error = result.exception
                            )
                        }
                    }
                }
            }
        }

    private fun loadDefaultFallback(): LottieResult<LottieComposition> =
        LottieCompositionFactory.fromRawResSync(
            appContext,
            R.raw.minimal_vertical_liquid_bar,
            LottiePreset.ID_LIQUID_BAR
        )

    private fun loadFromFile(
        file: File,
        isZip: Boolean,
        cacheKey: String
    ): LottieResult<LottieComposition> {
        return try {
            FileInputStream(file).use { stream ->
                if (isZip) {
                    ZipInputStream(BufferedInputStream(stream)).use { zipStream ->
                        LottieCompositionFactory.fromZipStreamSync(appContext, zipStream, cacheKey)
                    }
                } else {
                    LottieCompositionFactory.fromJsonInputStreamSync(BufferedInputStream(stream), cacheKey)
                }
            }
        } catch (t: Throwable) {
            LottieResult(t)
        }
    }

    private fun readHeaderBytes(file: File, count: Int): ByteArray {
        val bytes = ByteArray(count)
        val read = FileInputStream(file).use { it.read(bytes) }
        return if (read > 0) bytes.copyOf(read) else ByteArray(0)
    }

    private fun isZipHeader(header: ByteArray): Boolean =
        header.size >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()

    private fun startsWithJsonObject(file: File): Boolean {
        return FileInputStream(file).use { stream ->
            val buf = ByteArray(64)
            val count = stream.read(buf)
            for (i in 0 until count) {
                val c = buf[i].toInt().toChar()
                if (c.isWhitespace() || c == '\uFEFF') continue
                return c == '{'
            }
            false
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    companion object {
        private const val PRESETS_DIR_NAME = "lottie_presets"
        private const val MAX_FILE_BYTES = 5L * 1024L * 1024L
    }
}
