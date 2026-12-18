package com.example.data.ai

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.google.ai.edge.litertlm.ActivationDataType
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singleton lifecycle manager for the on-device LiteRT-LM [Engine].
 *
 * Owns a dedicated single-thread executor so engine initialization, conversation creation, and
 * teardown stay serialized on one thread. Prefers [Backend.GPU] when configured to
 * [InferenceBackendPreference.GPU_AUTO] and falls back seamlessly to a performance-core-capped
 * [Backend.CPU] configuration when OpenCL/GPU acceleration is unavailable.
 */
@Singleton
class LiteRtEngineManager @Inject constructor(
    @ApplicationContext private val context: Context,
    val modelDownloadManager: ModelDownloadManager
) {
    private val engineExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LiteRtEngineThread").apply { isDaemon = true }
    }

    /** Dedicated single-thread dispatcher owning all LiteRT-LM [Engine] and Conversation calls. */
    val engineDispatcher: CoroutineDispatcher = engineExecutor.asCoroutineDispatcher()

    private val scope = CoroutineScope(SupervisorJob() + engineDispatcher)
    private val engineMutex = Mutex()
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _backendPreference = MutableStateFlow(
        InferenceBackendPreference.fromKey(prefs.getString(KEY_BACKEND_PREF, null))
    )
    /** Persisted hardware backend preference (`GPU (Auto)` vs `CPU (4 Threads)`). */
    val backendPreference: StateFlow<InferenceBackendPreference> = _backendPreference.asStateFlow()

    private val _activeBackendLabel = MutableStateFlow("Initializing")
    /** Human-readable label describing the currently active inference backend (e.g. `"GPU"` or `"CPU"`). */
    val activeBackendLabel: StateFlow<String> = _activeBackendLabel.asStateFlow()

    @Volatile
    private var engineDeferred: Deferred<Engine>? = null
    private var currentEngine: Engine? = null

    init {
        startInitialization()
    }

    /** Persists a new [preference] (`GPU_AUTO` or `CPU_ONLY`) for subsequent engine loads. */
    fun setBackendPreference(preference: InferenceBackendPreference) {
        if (_backendPreference.value == preference) return
        prefs.edit { putString(KEY_BACKEND_PREF, preference.storageKey) }
        _backendPreference.value = preference
    }

    /**
     * Starts engine initialization if not already in flight and returns the shared [Deferred].
     */
    fun startInitialization(): Deferred<Engine> {
        val existing = engineDeferred
        if (existing != null) return existing

        val deferred = scope.async {
            engineMutex.withLock {
                currentEngine?.let { return@withLock it }
                initializeEngineLocked()
            }
        }
        engineDeferred = deferred
        return deferred
    }

    /** Suspends until the active LiteRT-LM [Engine] is initialized and returns it. */
    suspend fun getEngine(): Engine {
        return startInitialization().await()
    }

    /**
     * Closes any currently loaded [Engine] exactly once on [engineDispatcher] and initializes
     * a fresh instance for the currently selected model and backend preference.
     */
    suspend fun reloadEngine(): Engine = withContext(engineDispatcher) {
        engineMutex.withLock {
            closeCurrentEngineLocked()
            engineDeferred = null
            val freshEngine = initializeEngineLocked()
            engineDeferred = scope.async { freshEngine }
            freshEngine
        }
    }

    private fun initializeEngineLocked(): Engine {
        val logSeverity = if (BuildConfig.DEBUG) LogSeverity.WARNING else LogSeverity.ERROR
        Engine.setNativeMinLogSeverity(logSeverity)

        val modelFile = modelDownloadManager.getSelectedModelFile()
        val selectedModel = modelDownloadManager.getSelectedModel()

        if (modelFile == null || !modelFile.exists()) {
            _activeBackendLabel.value = "Model missing"
            val errorMsg = "No model file found for '${selectedModel.name}'. Please download the model using the Model Manager."
            Log.e(TAG, errorMsg)
            throw FileNotFoundException(errorMsg)
        }

        val startMs = SystemClock.elapsedRealtime()
        val preference = _backendPreference.value

        val (initializedEngine, backendLabel) = if (preference == InferenceBackendPreference.GPU_AUTO) {
            tryInitializeGpuBackend(modelFile) ?: initializeCpuBackend(modelFile)
        } else {
            initializeCpuBackend(modelFile)
        }

        val elapsedMs = SystemClock.elapsedRealtime() - startMs
        currentEngine = initializedEngine
        _activeBackendLabel.value = backendLabel
        Log.i(
            TAG,
            "LiteRT-LM initialized ${selectedModel.name} on $backendLabel in ${elapsedMs}ms (maxNumTokens=$MAX_CONTEXT_TOKENS)"
        )
        return initializedEngine
    }

    private fun tryInitializeGpuBackend(modelFile: File): Pair<Engine, String>? {
        return try {
            val config = EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.GPU(),
                maxNumTokens = MAX_CONTEXT_TOKENS,
                cacheDir = context.cacheDir.absolutePath,
                // FLOAT32 activations avoid FP16 <pad>/empty replies and scrambled digits on Android GPUs.
                activationDataType = ActivationDataType.FLOAT32
            )
            // Store engine only after initialize() returns; never close an engine whose initialize() threw.
            val candidate = Engine(config)
            candidate.initialize()
            candidate to "GPU"
        } catch (e: Exception) {
            Log.w(TAG, "GPU backend initialization failed (${e.message}); falling back to CPU")
            null
        }
    }

    private fun initializeCpuBackend(modelFile: File): Pair<Engine, String> {
        val threadCount = computeOptimalCpuThreads()
        val config = EngineConfig(
            modelPath = modelFile.absolutePath,
            backend = Backend.CPU(threadCount = threadCount),
            maxNumTokens = MAX_CONTEXT_TOKENS,
            cacheDir = context.cacheDir.absolutePath
        )
        val candidate = Engine(config)
        candidate.initialize()
        return candidate to "CPU ($threadCount threads)"
    }

    private fun computeOptimalCpuThreads(): Int {
        // Capping at 4 performance threads avoids big.LITTLE efficiency-core contention on ARM SoCs.
        val availableCores = Runtime.getRuntime().availableProcessors()
        return (availableCores / 2).coerceIn(2, MAX_CPU_PERF_THREADS)
    }

    private fun closeCurrentEngineLocked() {
        val existing = currentEngine ?: return
        currentEngine = null
        try {
            existing.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error closing LiteRT-LM engine: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "LiteRtEngineManager"
        private const val PREFS_NAME = "model_manager_prefs"
        private const val KEY_BACKEND_PREF = "key_inference_backend_preference"
        private const val MAX_CONTEXT_TOKENS = 4096
        private const val MAX_CPU_PERF_THREADS = 4
    }
}
