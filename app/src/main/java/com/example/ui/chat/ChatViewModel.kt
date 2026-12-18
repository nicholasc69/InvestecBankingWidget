package com.example.ui.chat

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BankingToolSet
import com.example.data.ai.InferenceBackendPreference
import com.example.data.ai.LiteRtEngineManager
import com.example.data.ai.ModelDownloadManager
import com.example.data.ai.ModelInfo
import com.example.data.model.BankAccountEntity
import com.example.data.repository.BankRepository
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.tool
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * ViewModel managing the on-device LiteRT-LM conversation lifecycle, model & backend switching,
 * streamed token generation, cancellation, context resets, and active-profile account context for
 * [ChatScreen].
 */
@HiltViewModel
class ChatViewModel @Inject constructor(
    application: Application,
    private val repository: BankRepository,
    private val engineManager: LiteRtEngineManager,
    val downloadManager: ModelDownloadManager
) : AndroidViewModel(application) {

    private val systemPrompt: String by lazy {
        try {
            getApplication<Application>().assets.open("system_prompt.txt").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading system_prompt.txt from assets", e)
            ""
        }
    }

    /** Independent scope pinned to the engine's single-thread dispatcher so cleanup completes even after [onCleared]. */
    private val conversationScope = CoroutineScope(SupervisorJob() + engineManager.engineDispatcher)
    private val conversationMutex = Mutex()

    val messages = mutableStateListOf<Message>()
    var inputText by mutableStateOf("")
    var isInitializing by mutableStateOf(true)
    var isGenerating by mutableStateOf(false)
        private set
    var initializationError by mutableStateOf<String?>(null)
    var showModelManager by mutableStateOf(false)

    val selectedModelId: StateFlow<String> = downloadManager.selectedModelId
    val downloadStates = downloadManager.downloadStates
    val activeBackendLabel: StateFlow<String> = engineManager.activeBackendLabel
    val backendPreference: StateFlow<InferenceBackendPreference> = engineManager.backendPreference

    val accounts: StateFlow<List<BankAccountEntity>> = repository.getAccountsFlow()
        .map { allAccounts ->
            val selectedProfileId = repository.getSelectedProfileId()
            val profileAccounts = if (!selectedProfileId.isNullOrBlank()) {
                allAccounts.filter { it.profileId == selectedProfileId }
            } else {
                allAccounts
            }
            profileAccounts.ifEmpty { allAccounts }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    init {
        initializeEngine()
    }

    /** Refreshes local model statuses and opens the Model Manager dialog. */
    fun openModelManager() {
        downloadManager.refreshAllModelStates()
        showModelManager = true
    }

    /** Dismisses the Model Manager dialog. */
    fun closeModelManager() {
        showModelManager = false
    }

    /** Initiates a download for [model] via [ModelDownloadManager]. */
    fun downloadModel(model: ModelInfo, customUrl: String? = null) {
        downloadManager.downloadModel(model, customUrl)
    }

    /** Cancels an active download for [modelId]. */
    fun cancelDownload(modelId: String) {
        downloadManager.cancelDownload(modelId)
    }

    /** Deletes downloaded weights for [modelId]. */
    fun deleteModel(modelId: String) {
        downloadManager.deleteModel(modelId)
    }

    /** Switches the active model to [modelId] and reloads the LiteRT-LM engine and conversation. */
    fun selectAndSwitchModel(modelId: String) {
        downloadManager.setSelectedModel(modelId)
        reinitializeEngine()
    }

    /** Updates the hardware acceleration preference (GPU Auto vs CPU) and reloads the engine. */
    fun selectBackendPreference(preference: InferenceBackendPreference) {
        if (engineManager.backendPreference.value == preference) return
        engineManager.setBackendPreference(preference)
        reinitializeEngine()
    }

    /** Signals the active LiteRT-LM conversation to cancel streaming token generation immediately. */
    fun stopGeneration() {
        if (!isGenerating) return
        try {
            conversation?.cancelProcess()
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling generation: ${e.message}")
        }
    }

    /**
     * Resets the active chat conversation and KV-cache while keeping the warm [Engine] loaded,
     * restoring crisp latency after long multi-turn sessions.
     */
    fun resetConversation() {
        if (isInitializing) return
        conversationScope.launch {
            withContext(Dispatchers.Main) {
                isInitializing = true
            }
            try {
                conversationMutex.withLock {
                    releaseConversationLocked()
                    val activeEngine = engine ?: engineManager.getEngine().also { engine = it }
                    conversation = activeEngine.createConversation(buildConversationConfig())
                }
                withContext(Dispatchers.Main) {
                    messages.clear()
                    messages.add(Message(text = WELCOME_MESSAGE, isUser = false))
                    isInitializing = false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to reset conversation", e)
                withContext(Dispatchers.Main) {
                    isInitializing = false
                }
            }
        }
    }

    /** Tears down the current conversation and reloads [LiteRtEngineManager] with the selected model/backend. */
    fun reinitializeEngine() {
        isInitializing = true
        initializationError = null

        conversationScope.launch {
            try {
                conversationMutex.withLock {
                    releaseConversationLocked()
                    engine = null
                    val newEngine = engineManager.reloadEngine()
                    engine = newEngine
                    conversation = newEngine.createConversation(buildConversationConfig())
                }
                withContext(Dispatchers.Main) {
                    isInitializing = false
                    val currentModelName = downloadManager.getSelectedModel().name
                    val backend = engineManager.activeBackendLabel.value
                    messages.add(
                        Message(
                            text = "Engine ready: **$currentModelName** on **$backend**.",
                            isUser = false,
                            isSystem = true
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to re-initialize engine", e)
                withContext(Dispatchers.Main) {
                    isInitializing = false
                    initializationError = e.message
                    messages.add(
                        Message(
                            text = "Failed to load model: ${e.localizedMessage ?: e.message}. Tap the model button to download a model.",
                            isUser = false,
                            isSystem = true
                        )
                    )
                }
            }
        }
    }

    private fun initializeEngine() {
        Log.d(TAG, "Requesting LiteRT-LM Engine from LiteRtEngineManager")
        conversationScope.launch {
            try {
                val newEngine = engineManager.getEngine()
                conversationMutex.withLock {
                    engine = newEngine
                    conversation = newEngine.createConversation(buildConversationConfig())
                }
                withContext(Dispatchers.Main) {
                    isInitializing = false
                    if (messages.isEmpty()) {
                        messages.add(Message(text = WELCOME_MESSAGE, isUser = false))
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize engine", e)
                withContext(Dispatchers.Main) {
                    isInitializing = false
                    initializationError = e.message
                    messages.add(
                        Message(
                            text = "Model initialisation warning: ${e.localizedMessage ?: e.message}\nTap the Model button at the top to download gemma-4-e2b-it or gemma-4-e4b-it.",
                            isUser = false,
                            isSystem = true
                        )
                    )
                }
            }
        }
    }

    private fun buildConversationConfig(): ConversationConfig {
        return ConversationConfig(
            systemInstruction = Contents.of(systemPrompt),
            tools = listOf(tool(BankingToolSet(repository))),
            samplerConfig = SamplerConfig(
                topK = SAMPLER_TOP_K,
                topP = SAMPLER_TOP_P,
                temperature = SAMPLER_TEMPERATURE
            ),
            automaticToolCalling = true,
            prefillPrefaceOnInit = true,
            maxOutputToken = MAX_OUTPUT_TOKENS,
            thinkingConfig = ThinkingConfig(enableThinking = false)
        )
    }

    private suspend fun releaseConversationLocked() {
        while (isGenerating) {
            try {
                conversation?.cancelProcess()
            } catch (_: Exception) {
                // Ignore if already cancelling
            }
            delay(50L)
        }
        val existing = conversation ?: return
        conversation = null
        try {
            existing.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error closing conversation: ${e.message}")
        }
    }

    /** Updates the draft prompt text in the chat composer. */
    fun onInputTextChanged(text: String) {
        inputText = text
    }

    /** Populates and submits a preset banking [prompt] if the engine is idle and ready. */
    fun sendQuickPrompt(prompt: String) {
        if (prompt.isBlank() || isInitializing || isGenerating) return
        inputText = prompt
        if (conversation != null) {
            sendMessage()
        }
    }

    /**
     * Sends [inputText] to the active LiteRT-LM conversation and streams generated tokens into
     * [messages] (guarded against concurrent invocations via [isGenerating]).
     */
    fun sendMessage() {
        val query = inputText
        if (query.isBlank() || isInitializing || isGenerating) return

        val currentConversation = conversation ?: return

        isGenerating = true
        messages.add(Message(text = query, isUser = true))
        inputText = ""

        val botMessageIndex = messages.size
        messages.add(Message(text = "*Analyzing your request...*", isUser = false))

        conversationScope.launch {
            val responseBuilder = StringBuilder()
            val requestStartMs = SystemClock.elapsedRealtime()
            var firstTokenMs = -1L
            var chunkCount = 0
            var lastUiUpdateTime = 0L

            try {
                currentConversation.sendMessageStream(query).collect { token ->
                    val cleanToken = token.toString()
                    if (cleanToken.isNotEmpty()) {
                        if (firstTokenMs < 0L) {
                            firstTokenMs = SystemClock.elapsedRealtime() - requestStartMs
                        }
                        chunkCount++
                        responseBuilder.append(cleanToken)
                        val currentTime = SystemClock.elapsedRealtime()
                        if ((currentTime - lastUiUpdateTime) >= STREAM_UI_FLUSH_INTERVAL_MS) {
                            lastUiUpdateTime = currentTime
                            val snapshot = responseBuilder.toString()
                            withContext(Dispatchers.Main) {
                                if (botMessageIndex < messages.size) {
                                    messages[botMessageIndex] = Message(text = snapshot, isUser = false)
                                }
                            }
                        }
                    }
                }

                val finalText = responseBuilder.toString().trim()
                val totalMs = (SystemClock.elapsedRealtime() - requestStartMs).coerceAtLeast(1L)
                val chunksPerSec = (chunkCount * 1000.0) / totalMs
                Log.i(
                    TAG,
                    "Response complete on ${engineManager.activeBackendLabel.value}: " +
                        "TTFT=${firstTokenMs}ms, total=${totalMs}ms, chunks=$chunkCount (${"%.1f".format(chunksPerSec)} chunks/s), chars=${finalText.length}"
                )

                val displayText = if (finalText.isNotBlank()) {
                    finalText
                } else {
                    Log.w(
                        TAG,
                        "Model returned empty response on ${engineManager.activeBackendLabel.value} after ${totalMs}ms (chunks=$chunkCount)"
                    )
                    "I didn't receive a response from the on-device model. Please try tapping **New Chat** or switching to **CPU (4 Threads)** in Model Manager."
                }

                withContext(Dispatchers.Main) {
                    if (botMessageIndex < messages.size) {
                        messages[botMessageIndex] = Message(text = displayText, isUser = false)
                    }
                }
            } catch (_: CancellationException) {
                val partial = responseBuilder.toString()
                withContext(Dispatchers.Main) {
                    if (botMessageIndex < messages.size) {
                        messages[botMessageIndex] = Message(
                            text = if (partial.isNotBlank()) "$partial\n\n*Response stopped.*" else "*Response stopped.*",
                            isUser = false
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sending message", e)
                val partial = responseBuilder.toString()
                withContext(Dispatchers.Main) {
                    val errorMessage = if (partial.isNotBlank()) {
                        "$partial\n\n*Generation interrupted.*"
                    } else {
                        "Error: ${e.localizedMessage ?: "Unknown error"}"
                    }
                    if (botMessageIndex < messages.size) {
                        messages[botMessageIndex] = Message(text = errorMessage, isUser = false)
                    } else {
                        messages.add(Message(text = errorMessage, isUser = false))
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isGenerating = false
                }
            }
        }
    }

    override fun onCleared() {
        conversationScope.launch {
            conversationMutex.withLock {
                releaseConversationLocked()
            }
        }.invokeOnCompletion {
            conversationScope.cancel()
        }
    }

    companion object {
        private const val TAG = "ChatViewModel"
        private const val STREAM_UI_FLUSH_INTERVAL_MS = 65L
        private const val SAMPLER_TOP_K = 40
        private const val SAMPLER_TOP_P = 0.95
        private const val SAMPLER_TEMPERATURE = 0.4
        private const val MAX_OUTPUT_TOKENS = 512

        private const val WELCOME_MESSAGE =
            "Welcome! I'm **Alex**, your Investec Private Banking assistant.\n\n" +
                "I can help you review your **Private Bank**, **Savings & Deposit**, **Foreign Currency**, and **Card** accounts—from daily cash flow and spending trends to optimizing idle cash.\n\n" +
                "Tap a suggested prompt below or ask me anything to get started."
    }
}
