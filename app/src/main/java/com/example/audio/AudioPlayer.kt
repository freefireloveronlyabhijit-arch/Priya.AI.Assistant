package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

class AudioPlayer {
    private val TAG = "AudioPlayer"

    private val sampleRate = 24000
    private val channelConfig = AudioFormat.CHANNEL_OUT_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat) * 2

    private var audioTrack: AudioTrack? = null
    private var isPlaying = false
    private var playbackJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    // Channel to queue incoming base64 PCM audio data
    private val audioQueue = Channel<ByteArray>(Channel.UNLIMITED)

    // Callbacks to monitor player activity
    var onPlaybackStarted: (() -> Unit)? = null
    var onPlaybackFinished: (() -> Unit)? = null
    var onAudioDataPlayed: ((Float) -> Unit)? = null // For output audio level visualization

    fun start() {
        if (isPlaying) return
        isPlaying = true

        try {
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(audioFormat)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelConfig)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack?.play()

            playbackJob = scope.launch {
                var isCurrentlyPlayingAudio = false
                while (isPlaying) {
                    val pcmData = audioQueue.receiveCatching().getOrNull() ?: break
                    
                    if (!isCurrentlyPlayingAudio) {
                        isCurrentlyPlayingAudio = true
                        onPlaybackStarted?.invoke()
                    }

                    // Feed to AudioTrack
                    val writtenBytes = audioTrack?.write(pcmData, 0, pcmData.size) ?: -1
                    if (writtenBytes > 0) {
                        // Estimate amplitude for UI visualization of Priya's speaking waveform
                        var sum = 0.0
                        val shortsCount = writtenBytes / 2
                        for (i in 0 until shortsCount) {
                            val low = pcmData[i * 2].toInt() and 0xFF
                            val high = pcmData[i * 2 + 1].toInt()
                            val shortVal = ((high shl 8) or low).toShort()
                            sum += shortVal * shortVal
                        }
                        val rms = if (shortsCount > 0) Math.sqrt(sum / shortsCount) else 0.0
                        val normalizedAmplitude = (rms / 8000.0).coerceIn(0.0, 1.0).toFloat()
                        onAudioDataPlayed?.invoke(normalizedAmplitude)
                    }

                    // Check if queue is empty to invoke finished callback
                    if (audioQueue.isEmpty) {
                        isCurrentlyPlayingAudio = false
                        onPlaybackFinished?.invoke()
                        onAudioDataPlayed?.invoke(0f)
                    }
                }
            }
            Log.d(TAG, "AudioPlayer started successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting AudioTrack: ${e.message}", e)
        }
    }

    fun playAudioChunk(base64Data: String) {
        try {
            val pcmData = Base64.decode(base64Data, Base64.NO_WRAP)
            audioQueue.trySend(pcmData)
        } catch (e: Exception) {
            Log.e(TAG, "Error decoding or queueing audio chunk: ${e.message}")
        }
    }

    fun stopAndClear() {
        // Stop background thread playback immediately
        while (audioQueue.tryReceive().isSuccess) {
            // Drain queue
        }

        try {
            audioTrack?.apply {
                if (playState == AudioTrack.PLAYSTATE_PLAYING) {
                    stop()
                }
                flush()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping AudioTrack: ${e.message}")
        }

        onAudioDataPlayed?.invoke(0f)
        onPlaybackFinished?.invoke()
        Log.d(TAG, "AudioPlayer stopped and queue cleared")
    }

    fun release() {
        isPlaying = false
        playbackJob?.cancel()
        playbackJob = null
        
        stopAndClear()
        
        try {
            audioTrack?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing AudioTrack: ${e.message}")
        } finally {
            audioTrack = null
        }
    }
}
