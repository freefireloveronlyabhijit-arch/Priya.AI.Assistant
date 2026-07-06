package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class AudioStreamer(private val context: Context) {
    private val TAG = "AudioStreamer"
    
    private val sampleRate = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat) * 2

    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private var recordingJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    // Flow that emits base64 encoded audio chunks
    private val _audioChunksFlow = MutableSharedFlow<String>(extraBufferCapacity = 100)
    val audioChunksFlow: SharedFlow<String> = _audioChunksFlow

    // Callback when speech amplitude is detected above threshold (VAD)
    var onVoiceDetected: (() -> Unit)? = null
    // Callback to pass live amplitude for the waveform visualizer (values from 0.0f to 1.0f)
    var onAmplitudeChanged: ((Float) -> Unit)? = null

    // Threshold for interruption VAD (adjustable)
    private val vadThreshold = 1500.0 // RMS threshold
    private var speakDetectionCounter = 0
    private val requiredConsecutiveFrames = 3 // ~150ms of active speaking to trigger interruption

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (isRecording) return
        
        try {
            audioRecord = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val attributionContext = context.createAttributionContext("microphone")
                AudioRecord.Builder()
                    .setAudioSource(MediaRecorder.AudioSource.MIC)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(audioFormat)
                            .setSampleRate(sampleRate)
                            .setChannelMask(channelConfig)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setContext(attributionContext)
                    .build()
            } else {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    bufferSize
                )
            }

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord could not be initialized")
                return
            }

            audioRecord?.startRecording()
            isRecording = true
            speakDetectionCounter = 0

            recordingJob = scope.launch {
                val buffer = ShortArray(1024)
                while (isRecording) {
                    val readSize = audioRecord?.read(buffer, 0, buffer.size) ?: -1
                    if (readSize > 0) {
                        // Calculate RMS (Root Mean Square) for volume visualization and VAD
                        var sum = 0.0
                        for (i in 0 until readSize) {
                            sum += buffer[i] * buffer[i]
                        }
                        val rms = if (readSize > 0) sqrt(sum / readSize) else 0.0
                        
                        // Scale amplitude to 0f - 1f for the UI visualizer
                        val maxRmsValue = 8000.0 // Reasonable normal speaking peak
                        val normalizedAmplitude = (rms / maxRmsValue).coerceIn(0.0, 1.0).toFloat()
                        onAmplitudeChanged?.invoke(normalizedAmplitude)

                        // Voice Activity Detection (VAD) for auto-interruption
                        if (rms > vadThreshold) {
                            speakDetectionCounter++
                            if (speakDetectionCounter >= requiredConsecutiveFrames) {
                                onVoiceDetected?.invoke()
                            }
                        } else {
                            speakDetectionCounter = 0
                        }

                        // Convert short array buffer to byte array
                        val byteBuffer = ByteArray(readSize * 2)
                        for (i in 0 until readSize) {
                            val value = buffer[i]
                            byteBuffer[i * 2] = (value.toInt() and 0x00FF).toByte()
                            byteBuffer[i * 2 + 1] = ((value.toInt() shr 8) and 0x00FF).toByte()
                        }

                        // Encode to base64 and emit
                        val base64Chunk = Base64.encodeToString(byteBuffer, Base64.NO_WRAP)
                        _audioChunksFlow.emit(base64Chunk)
                    }
                }
            }
            Log.d(TAG, "Recording started successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting AudioRecord: ${e.message}", e)
        }
    }

    fun stopRecording() {
        isRecording = false
        recordingJob?.cancel()
        recordingJob = null
        
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping AudioRecord: ${e.message}")
        } finally {
            audioRecord = null
        }
        onAmplitudeChanged?.invoke(0f)
        Log.d(TAG, "Recording stopped")
    }

    fun release() {
        stopRecording()
    }
}
