package com.example.tool

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import com.example.database.MemoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class ToolManager(
    private val context: Context,
    private val memoryRepository: MemoryRepository
) {
    private val TAG = "ToolManager"

    // Callback to trigger Memory Hub in UI
    var onShowMemoryHubRequested: (() -> Unit)? = null

    // Map of tool name to implementation
    suspend fun executeTool(name: String, args: String): String = withContext(Dispatchers.Main) {
        Log.d(TAG, "Executing tool: $name with args: $args")
        try {
            val jsonArgs = JSONObject(args)
            val result = when (name) {
                "openWebsite" -> openWebsite(jsonArgs.optString("url"))
                "searchGoogle" -> searchGoogle(jsonArgs.optString("query"))
                "openYouTube" -> openYouTube(jsonArgs.optString("query"))
                "openMaps" -> openMaps(jsonArgs.optString("query"))
                "copyToClipboard" -> copyToClipboard(jsonArgs.optString("text"))
                "rememberFact" -> rememberFact(
                    jsonArgs.optString("category"),
                    jsonArgs.optString("tag"),
                    jsonArgs.optString("text"),
                    jsonArgs.optInt("importance", 3)
                )
                "forgetFact" -> forgetFact(jsonArgs.optString("tag"))
                "forgetEverything" -> forgetEverything()
                "showMemoryHub" -> showMemoryHub()
                "exportMemories" -> exportMemories()
                "importMemories" -> importMemories(jsonArgs.optString("jsonData"))
                else -> {
                    val errorMsg = "Unknown tool: $name"
                    Log.e(TAG, errorMsg)
                    JSONObject().put("success", false).put("message", errorMsg)
                }
            }
            result.toString()
        } catch (e: Exception) {
            Log.e(TAG, "Error executing tool $name: ${e.message}", e)
            JSONObject().put("success", false).put("message", e.message ?: "Execution error").toString()
        }
    }

    private suspend fun rememberFact(category: String, tag: String, text: String, importance: Int): JSONObject {
        val finalCategory = if (category.isBlank()) "knowledge" else category
        val finalTag = if (tag.isBlank()) "fact_${System.currentTimeMillis()}" else tag
        memoryRepository.insertFact(finalCategory, finalTag, text, importance)
        return JSONObject().apply {
            put("success", true)
            put("message", "Fact remembered successfully under category: $finalCategory, tag: $finalTag.")
        }
    }

    private suspend fun forgetFact(tag: String): JSONObject {
        if (tag.isBlank()) {
            return JSONObject().put("success", false).put("message", "Tag is required to forget a fact.")
        }
        memoryRepository.deleteFactByTag(tag)
        return JSONObject().apply {
            put("success", true)
            put("message", "Fact with tag '$tag' forgotten successfully.")
        }
    }

    private suspend fun forgetEverything(): JSONObject {
        memoryRepository.clearAllFacts()
        memoryRepository.clearAllTurns()
        return JSONObject().apply {
            put("success", true)
            put("message", "All long-term memories and conversation histories have been completely wiped.")
        }
    }

    private fun showMemoryHub(): JSONObject {
        onShowMemoryHubRequested?.invoke()
        return JSONObject().apply {
            put("success", true)
            put("message", "Showing the visual Memory Hub to the user.")
        }
    }

    private suspend fun exportMemories(): JSONObject {
        val jsonString = memoryRepository.exportMemoriesToJsonString()
        return JSONObject().apply {
            put("success", true)
            put("jsonData", jsonString)
            put("message", "Memories exported successfully.")
        }
    }

    private suspend fun importMemories(jsonData: String): JSONObject {
        val success = memoryRepository.importMemoriesFromJsonString(jsonData)
        return if (success) {
            JSONObject().apply {
                put("success", true)
                put("message", "Memories imported successfully.")
            }
        } else {
            JSONObject().apply {
                put("success", false)
                put("message", "Failed to import memories. Please check the JSON format.")
            }
        }
    }

    private fun openWebsite(url: String): JSONObject {
        var formattedUrl = url.trim()
        if (!formattedUrl.startsWith("http://") && !formattedUrl.startsWith("https://")) {
            formattedUrl = "https://$formattedUrl"
        }
        
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(formattedUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Log.d(TAG, "Opened website: $formattedUrl")
            JSONObject().put("success", true).put("message", "Successfully opened website: $formattedUrl")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open website: ${e.message}")
            JSONObject().put("success", false).put("message", "Could not open website: ${e.message}")
        }
    }

    private fun searchGoogle(query: String): JSONObject {
        val searchUrl = "https://www.google.com/search?q=${Uri.encode(query)}"
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Log.d(TAG, "Searched Google for: $query")
            JSONObject().put("success", true).put("message", "Successfully searched Google for: $query")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to search Google: ${e.message}")
            JSONObject().put("success", false).put("message", "Could not search Google: ${e.message}")
        }
    }

    private fun openYouTube(query: String): JSONObject {
        val youtubeUrl = "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(youtubeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Log.d(TAG, "Opened YouTube for: $query")
            JSONObject().put("success", true).put("message", "Successfully opened YouTube for query: $query")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open YouTube: ${e.message}")
            JSONObject().put("success", false).put("message", "Could not open YouTube: ${e.message}")
        }
    }

    private fun openMaps(query: String): JSONObject {
        val mapUri = Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        return try {
            val intent = Intent(Intent.ACTION_VIEW, mapUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Log.d(TAG, "Opened Maps for: $query")
            JSONObject().put("success", true).put("message", "Successfully opened Google Maps for location: $query")
        } catch (e: Exception) {
            // Fallback to web maps
            val mapsWebUrl = "https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}"
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mapsWebUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                JSONObject().put("success", true).put("message", "Successfully opened Google Maps in browser for location: $query")
            } catch (ex: Exception) {
                Log.e(TAG, "Failed to open Maps: ${ex.message}")
                JSONObject().put("success", false).put("message", "Could not open Google Maps: ${ex.message}")
            }
        }
    }

    private fun copyToClipboard(text: String): JSONObject {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Priya AI Assistant", text)
            clipboard.setPrimaryClip(clip)
            
            Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
            Log.d(TAG, "Copied text to clipboard: $text")
            JSONObject().put("success", true).put("message", "Successfully copied text to clipboard.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy to clipboard: ${e.message}")
            JSONObject().put("success", false).put("message", "Could not copy to clipboard: ${e.message}")
        }
    }
}
