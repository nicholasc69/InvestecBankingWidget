package com.example.data.ai

import java.io.File

/**
 * Descriptor for a supported on-device LiteRT-LM Gemma model.
 *
 * @property id Stable identifier persisted in preferences.
 * @property name Human-readable display name shown in the UI.
 * @property fileName Expected `.litertlm` filename on disk.
 * @property downloadUrl Default HTTPS download URL for the model bundle.
 * @property sizeFormatted Approximate human-readable download size.
 * @property parameterCount Compact parameter badge text (e.g., `"2B"` or `"4B"`).
 * @property description Short capability summary shown in the Model Manager dialog.
 */
data class ModelInfo(
    val id: String,
    val name: String,
    val fileName: String,
    val downloadUrl: String,
    val sizeFormatted: String,
    val parameterCount: String,
    val description: String
)

/** Registry of on-device Gemma 4 LiteRT-LM models supported by the AI assistant. */
object ModelCatalog {
    val GEMMA_4_E2B = ModelInfo(
        id = "gemma-4-e2b-it",
        name = "Gemma 4 (2B IT)",
        fileName = "gemma-4-E2B-it.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
        sizeFormatted = "~1.5 GB",
        parameterCount = "2B",
        description = "Lightweight 2 billion parameter instruction-tuned model optimized for mobile CPUs & fast response times."
    )

    val GEMMA_4_E4B = ModelInfo(
        id = "gemma-4-e4b-it",
        name = "Gemma 4 (4B IT)",
        fileName = "gemma-4-E4B-it.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
        sizeFormatted = "~3.2 GB",
        parameterCount = "4B",
        description = "High-capacity 4 billion parameter instruction-tuned model for superior reasoning and complex tasks."
    )

    val ALL_MODELS = listOf(GEMMA_4_E2B, GEMMA_4_E4B)

    /** Resolves a [ModelInfo] by case-insensitive [id], defaulting to [GEMMA_4_E2B]. */
    fun getById(id: String): ModelInfo {
        return ALL_MODELS.find { it.id.equals(id, ignoreCase = true) } ?: GEMMA_4_E2B
    }
}

/** Download and local availability lifecycle states for a catalog model. */
sealed class DownloadState {
    /** No local weight file exists and no download is active. */
    data object NotDownloaded : DownloadState()

    /** Active streaming download with fractional [progress] (`0f..1f`) and throughput metrics. */
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long
    ) : DownloadState()

    /** Model weights are ready on disk at [file] (optionally loaded via debug ADB fallback). */
    data class Downloaded(val file: File, val isAdbFallback: Boolean = false) : DownloadState()

    /** Download failed or was rejected with a user-facing diagnostic [message]. */
    data class Error(val message: String) : DownloadState()
}

/**
 * User-selectable hardware acceleration mode for the on-device LiteRT-LM engine.
 *
 * @property storageKey Stable string persisted in local preferences.
 * @property label Human-readable label displayed in the Model Manager dialog.
 */
enum class InferenceBackendPreference(
    val storageKey: String,
    val label: String
) {
    /** Attempts GPU acceleration first and falls back automatically to 4-thread CPU if unavailable. */
    GPU_AUTO("gpu_auto", "GPU (Auto)"),

    /** Forces CPU execution capped at performance-core thread count. */
    CPU_ONLY("cpu_only", "CPU (4 Threads)");

    companion object {
        /** Resolves an [InferenceBackendPreference] from [key], defaulting to [GPU_AUTO]. */
        fun fromKey(key: String?): InferenceBackendPreference {
            return entries.find { it.storageKey == key } ?: GPU_AUTO
        }
    }
}
