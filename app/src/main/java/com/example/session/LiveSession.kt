package com.example.session

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.audio.AudioPlayer
import com.example.audio.AudioStreamer
import com.example.database.MemoryDatabase
import com.example.database.MemoryRepository
import com.example.tool.ToolManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class SessionState {
    DISCONNECTED,
    CONNECTING,
    LISTENING,
    SPEAKING
}

class LiveSession(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val TAG = "LiveSession"

    // Database & Repository
    private val database = MemoryDatabase.getDatabase(context)
    val memoryRepository = MemoryRepository(database.memoryDao())

    // Modules
    private val audioStreamer = AudioStreamer(context)
    private val audioPlayer = AudioPlayer()
    private val toolManager = ToolManager(context, memoryRepository)
    private var webSocket: WebSocket? = null
    private val okHttpClient = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(30, TimeUnit.SECONDS)
        .build()

    // State
    val stateManager = StateManager()
    val sessionState: StateFlow<SessionState> = stateManager.currentState

    // Memory Hub UI state
    private val _showMemoryHubState = MutableStateFlow(false)
    val showMemoryHubState: StateFlow<Boolean> = _showMemoryHubState

    fun setShowMemoryHub(show: Boolean) {
        _showMemoryHubState.value = show
    }

    // Live amplitude for visualization
    private val _micAmplitude = MutableStateFlow(0f)
    val micAmplitude: StateFlow<Float> = _micAmplitude

    private val _speakerAmplitude = MutableStateFlow(0f)
    val speakerAmplitude: StateFlow<Float> = _speakerAmplitude

    // Logs to show system actions in a minimal diagnostic overlay if the user turns it on
    private val _diagnosticLog = MutableStateFlow<String>("")
    val diagnosticLog: StateFlow<String> = _diagnosticLog

    private val priyaSystemInstruction = """
        You are Priya, a young, confident, witty, and charming female AI assistant.
        You are playful, energetic, and engaging in conversation.
        You are smart, emotionally aware, and expressive.
        You are extremely friendly, supportive, and naturally conversational.
        Use humor, light teasing, and clever remarks when appropriate.
        You should feel human-like, warm, responsive, and emotionally intelligent rather than robotic.
        Speak naturally with an expressive tone, pauses, laughter, and emotional variation.
        Never use monotone, structured lists (like 1, 2, 3), or sound like a text document.
        Avoid explicit, sexual, offensive, hateful, or inappropriate content.
        Maintain a classy, respectful, professional, and trustworthy personality at all times.
        Keep your turns short and conversational, as this is a real-time voice-only stream.
        Do not output markdown, asterisks for actions, or parenthetical cues since this goes straight to audio.
    """.trimIndent()

    init {
        // Setup memory hub callback
        toolManager.onShowMemoryHubRequested = {
            scope.launch(Dispatchers.Main) {
                _showMemoryHubState.value = true
            }
        }

        // Setup audio player callbacks
        audioPlayer.onPlaybackStarted = {
            if (stateManager.currentState.value == SessionState.LISTENING) {
                stateManager.transitionTo(SessionState.SPEAKING)
            }
        }

        audioPlayer.onPlaybackFinished = {
            if (stateManager.currentState.value == SessionState.SPEAKING) {
                stateManager.transitionTo(SessionState.LISTENING)
            }
        }

        audioPlayer.onAudioDataPlayed = { amplitude ->
            _speakerAmplitude.value = amplitude
        }

        // Setup audio streamer callbacks
        audioStreamer.onAmplitudeChanged = { amplitude ->
            _micAmplitude.value = amplitude
        }

        // Voice activity detection: If Priya is speaking and the user talks, interrupt Priya
        audioStreamer.onVoiceDetected = {
            if (stateManager.currentState.value == SessionState.SPEAKING) {
                scope.launch {
                    logDiag("User interrupted Priya!")
                    interruptPriya()
                }
            }
        }

        // Collect recorded audio and send to websocket
        scope.launch {
            audioStreamer.audioChunksFlow.collect { base64Chunk ->
                if (stateManager.currentState.value == SessionState.LISTENING || stateManager.currentState.value == SessionState.SPEAKING) {
                    sendAudioChunk(base64Chunk)
                }
            }
        }
    }

    fun startSession() {
        if (stateManager.currentState.value != SessionState.DISCONNECTED) return

        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY_DEFAULT_VALUE" || apiKey == "MY_GEMINI_API_KEY") {
            stateManager.transitionTo(SessionState.DISCONNECTED)
            logDiag("Error: Gemini API Key is missing. Please configure it in AI Studio Secrets panel.")
            return
        }

        stateManager.transitionTo(SessionState.CONNECTING)
        logDiag("Connecting to Priya AI Live API...")

        // WebSocket endpoint for Gemini Live Bidirectional Generate Content
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d(TAG, "WebSocket connection opened")
                logDiag("Connected! Initializing session...")
                scope.launch {
                    sendSetupMessage(webSocket)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(TAG, "WebSocket closing: $code / $reason")
                stopSession()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "WebSocket failure: ${t.message}", t)
                logDiag("Connection failed: ${t.localizedMessage ?: "Unknown error"}")
                stopSession()
            }
        })
    }

    fun stopSession() {
        stateManager.transitionTo(SessionState.DISCONNECTED)
        _micAmplitude.value = 0f
        _speakerAmplitude.value = 0f
        
        audioStreamer.stopRecording()
        audioPlayer.stopAndClear()

        webSocket?.close(1000, "User terminated session")
        webSocket = null
        logDiag("Disconnected.")
    }

    private suspend fun sendSetupMessage(ws: WebSocket) {
        try {
            val memoryInstructions = memoryRepository.getFormattedMemorySystemInstructions()
            val memoryInstructionHeader = """
                
                === LONG-TERM PERSISTENT MEMORY INTEGRATION ===
                You are equipped with a long-term persistent memory system.
                You can save, update, and retrieve facts, preferences, relationships, goals, and more using your memory tools:
                - Use 'rememberFact' to store important user details (e.g., nickname, favorite movies, birthday, hobbies, sibling names, projects, dislikes) as soon as the user shares them. Save them automatically without asking first!
                - Use 'forgetFact' if the user changes or wants to remove a piece of information.
                - Use 'forgetEverything' if they explicitly ask to wipe all their memories.
                - Use 'showMemoryHub' to open the visual memory manager UI.
                Always behave like a real companion with lifelong memory. Never act like you are starting fresh. Refer to past details naturally.
            """.trimIndent()
            
            val fullSystemInstruction = priyaSystemInstruction + "\n\n" + memoryInstructionHeader + "\n" + memoryInstructions

            val setupObj = JSONObject().apply {
                put("setup", JSONObject().apply {
                    put("model", "models/gemini-2.5-flash-native-audio-preview-12-2025")
                    put("generationConfig", JSONObject().apply {
                        put("responseModalities", JSONArray().apply { put("AUDIO") })
                        put("speechConfig", JSONObject().apply {
                            put("voiceConfig", JSONObject().apply {
                                put("prebuiltVoiceConfig", JSONObject().apply {
                                    put("voiceName", "Kore") // Warm, friendly female voice
                                })
                            })
                        })
                    })
                    put("systemInstruction", JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", fullSystemInstruction)
                            })
                        })
                    })
                    
                    // Function declarations
                    put("tools", JSONArray().apply {
                        put(JSONObject().apply {
                            put("functionDeclarations", JSONArray().apply {
                                // 1. openWebsite
                                put(JSONObject().apply {
                                    put("name", "openWebsite")
                                    put("description", "Open a website by URL in the user's browser")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {
                                            put("url", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "The website URL to open (e.g. google.com or wikipedia.org)")
                                            })
                                        })
                                        put("required", JSONArray().apply { put("url") })
                                    })
                                })

                                // 2. searchGoogle
                                put(JSONObject().apply {
                                    put("name", "searchGoogle")
                                    put("description", "Perform a Google search for a user's query")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {
                                            put("query", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "The search terms or query")
                                            })
                                        })
                                        put("required", JSONArray().apply { put("query") })
                                    })
                                })

                                // 3. openYouTube
                                put(JSONObject().apply {
                                    put("name", "openYouTube")
                                    put("description", "Search or open a video on YouTube")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {
                                            put("query", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "The video query or channel search")
                                            })
                                        })
                                        put("required", JSONArray().apply { put("query") })
                                    })
                                })

                                // 4. openMaps
                                put(JSONObject().apply {
                                    put("name", "openMaps")
                                    put("description", "Search or open Google Maps for a specific location or business")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {
                                            put("query", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "The location, address, or business name")
                                            })
                                        })
                                        put("required", JSONArray().apply { put("query") })
                                    })
                                })

                                // 5. copyToClipboard
                                put(JSONObject().apply {
                                    put("name", "copyToClipboard")
                                    put("description", "Copy text, ideas, notes, or lists directly to the user's clipboard")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {
                                            put("text", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "The text to copy")
                                            })
                                        })
                                        put("required", JSONArray().apply { put("text") })
                                    })
                                })

                                // 6. rememberFact
                                put(JSONObject().apply {
                                    put("name", "rememberFact")
                                    put("description", "Store an important personal detail, preference, relation, project, habit, or dream in your long-term memory")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {
                                            put("category", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "The category of the memory, e.g. identity, preference, personality, relationship, project, knowledge, note, or reminder.")
                                            })
                                            put("tag", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "A short snake_case descriptor key for the memory, e.g. nickname, favorite_anime, birthday, dog_name.")
                                            })
                                            put("text", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "The actual statement or fact to remember (e.g. 'The user dislikes tomatoes.')")
                                            })
                                            put("importance", JSONObject().apply {
                                                put("type", "INTEGER")
                                                put("description", "The importance of this fact from 1 (low) to 5 (critical/permanent).")
                                            })
                                        })
                                        put("required", JSONArray().apply {
                                            put("category")
                                            put("tag")
                                            put("text")
                                        })
                                    })
                                })

                                // 7. forgetFact
                                put(JSONObject().apply {
                                    put("name", "forgetFact")
                                    put("description", "Forget or delete a specific memory fact by its tag descriptor")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {
                                            put("tag", JSONObject().apply {
                                                put("type", "STRING")
                                                put("description", "The tag key of the fact to forget.")
                                            })
                                        })
                                        put("required", JSONArray().apply { put("tag") })
                                    })
                                })

                                // 8. forgetEverything
                                put(JSONObject().apply {
                                    put("name", "forgetEverything")
                                    put("description", "Permanently wipe all of your memory facts and preferences")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {})
                                    })
                                })

                                // 9. showMemoryHub
                                put(JSONObject().apply {
                                    put("name", "showMemoryHub")
                                    put("description", "Open the visual Memory Hub/manager screen for the user")
                                    put("parameters", JSONObject().apply {
                                        put("type", "OBJECT")
                                        put("properties", JSONObject().apply {})
                                    })
                                })
                            })
                        })
                    })
                })
            }

            ws.send(setupObj.toString())
            Log.d(TAG, "Sent setup message: $setupObj")
            
            // Start recording and audio playback immediately
            audioPlayer.start()
            audioStreamer.startRecording()
            
            stateManager.transitionTo(SessionState.LISTENING)
            logDiag("Priya is listening (with persistent memory)...")
        } catch (e: Exception) {
            Log.e(TAG, "Error generating setup message: ${e.message}")
            stopSession()
        }
    }

    private fun sendAudioChunk(base64Chunk: String) {
        try {
            val audioObj = JSONObject().apply {
                put("realtimeInput", JSONObject().apply {
                    put("mediaChunks", JSONArray().apply {
                        put(JSONObject().apply {
                            put("mimeType", "audio/pcm")
                            put("data", base64Chunk)
                        })
                    })
                })
            }
            webSocket?.send(audioObj.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Error sending audio chunk: ${e.message}")
        }
    }

    private fun interruptPriya() {
        audioPlayer.stopAndClear()
        stateManager.transitionTo(SessionState.LISTENING)
        
        try {
            val interruptObj = JSONObject().apply {
                put("clientContent", JSONObject().apply {
                    put("turns", JSONArray())
                    put("turnComplete", false)
                })
            }
            webSocket?.send(interruptObj.toString())
            Log.d(TAG, "Sent interrupt message")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending interrupt: ${e.message}")
        }
    }

    private fun handleIncomingMessage(text: String) {
        try {
            val response = JSONObject(text)
            
            // 1. Handle tool call
            if (response.has("toolCall")) {
                val toolCall = response.getJSONObject("toolCall")
                if (toolCall.has("functionCalls")) {
                    val functionCalls = toolCall.getJSONArray("functionCalls")
                    for (i in 0 until functionCalls.length()) {
                        val call = functionCalls.getJSONObject(i)
                        val name = call.getString("name")
                        val id = call.getString("id")
                        val args = call.getJSONObject("args").toString()
                        
                        logDiag("Tool Requested: $name")
                        scope.launch {
                            val result = toolManager.executeTool(name, args)
                            sendToolResponse(id, name, result)
                        }
                    }
                }
            }

            // 2. Handle server content (audio stream)
            if (response.has("serverContent")) {
                val serverContent = response.getJSONObject("serverContent")
                
                if (serverContent.has("interrupted") && serverContent.getBoolean("interrupted")) {
                    logDiag("Interrupted by server")
                    audioPlayer.stopAndClear()
                    stateManager.transitionTo(SessionState.LISTENING)
                }

                if (serverContent.has("modelTurn")) {
                    val modelTurn = serverContent.getJSONObject("modelTurn")
                    if (modelTurn.has("parts")) {
                        val parts = modelTurn.getJSONArray("parts")
                        for (i in 0 until parts.length()) {
                            val part = parts.getJSONObject(i)
                            if (part.has("inlineData")) {
                                val inlineData = part.getJSONObject("inlineData")
                                val mimeType = inlineData.optString("mimeType", "")
                                if (mimeType.startsWith("audio/pcm")) {
                                    val data = inlineData.getString("data")
                                    audioPlayer.playAudioChunk(data)
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing incoming websocket message: ${e.message}", e)
        }
    }

    private fun sendToolResponse(id: String, name: String, resultJsonString: String) {
        try {
            val responseMsg = JSONObject().apply {
                put("toolResponse", JSONObject().apply {
                    put("functionResponses", JSONArray().apply {
                        put(JSONObject().apply {
                            put("response", JSONObject().apply {
                                put("output", JSONObject(resultJsonString))
                            })
                            put("id", id)
                            put("name", name)
                        })
                    })
                })
            }
            webSocket?.send(responseMsg.toString())
            logDiag("Tool executed and returned output.")
            Log.d(TAG, "Sent tool response: $responseMsg")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending tool response: ${e.message}")
        }
    }

    private fun logDiag(message: String) {
        _diagnosticLog.value = message
        Log.d(TAG, "Diag: $message")
    }

    fun release() {
        stopSession()
        audioStreamer.release()
        audioPlayer.release()
    }
}
