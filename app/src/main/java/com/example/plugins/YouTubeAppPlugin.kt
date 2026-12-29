package com.example.plugins

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.ai.GeminiAiEngine
import com.example.data.local.ToolHistoryDao
import com.example.data.local.ToolHistoryEntity
import com.example.data.preferences.ZorvexSettingsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

private const val TAG = "YouTubeAppPlugin"

class YouTubeAppPlugin(
    private val context: Context,
    private val toolHistoryDao: ToolHistoryDao
) : ZorvexAppPlugin {

    companion object {
        const val PLUGIN_ID = "youtube_official_plugin"
        const val YOUTUBE_PACKAGE = "com.google.android.youtube"
        const val HISTORY_TOOL_TYPE = "YOUTUBE_PLUGIN"

        private val VIDEO_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
        private val WATCH_PARAM_REGEX = Regex("[?&]v=([a-zA-Z0-9_-]{11})")
        private val SHORT_LINK_REGEX = Regex("(?:youtu\\.be/|youtube\\.com/(?:shorts/|embed/|live/))([a-zA-Z0-9_-]{11})")

        fun extractYouTubeVideoId(input: String): String? {
            val trimmed = input.trim()
            if (trimmed.isEmpty()) return null
            if (VIDEO_ID_REGEX.matches(trimmed)) return trimmed
            SHORT_LINK_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            WATCH_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            return null
        }
    }

    override val metadata = AppPluginMetadata(
        id = PLUGIN_ID,
        name = "YouTube Plugin",
        targetPackage = YOUTUBE_PACKAGE,
        version = "1.0.0",
        description = "Official Android Intent & AI assistant plugin exclusively for YouTube search, playback, Shorts, Subscriptions, Channels, and Creator AI.",
        supportedActions = PluginActionCategory.entries,
        complianceNote = "Uses official Android Intents and PackageManager queries only. Does not scrape screens, bypass DRM, or run hidden background UI taps."
    )

    val activityHistoryFlow: Flow<List<ToolHistoryEntity>> =
        toolHistoryDao.observeByTool(HISTORY_TOOL_TYPE)

    override fun inspectTargetStatus(): AppPluginTargetStatus {
        val pm = context.packageManager
        return try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(YOUTUBE_PACKAGE, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(YOUTUBE_PACKAGE, 0)
            }
            AppPluginTargetStatus(
                isPackageInstalled = true,
                installedVersionName = pkgInfo.versionName ?: "Installed",
                deliveryMode = "Native YouTube App"
            )
        } catch (_: Exception) {
            AppPluginTargetStatus(
                isPackageInstalled = false,
                installedVersionName = null,
                deliveryMode = "Browser Fallback (youtube.com)"
            )
        }
    }

    override suspend fun executeAction(action: PluginActionCategory, queryOrUrl: String): AppPluginResult {
        val cleanQuery = queryOrUrl.trim()
        val status = inspectTargetStatus()

        val result = when (action) {
            PluginActionCategory.OPEN_HOME -> launchHome(status.isPackageInstalled)
            PluginActionCategory.SEARCH -> launchSearch(cleanQuery, status.isPackageInstalled)
            PluginActionCategory.PLAY_VIDEO -> launchVideo(cleanQuery, status.isPackageInstalled)
            PluginActionCategory.SHORTS -> launchYouTubeUri("https://www.youtube.com/shorts", "Opened YouTube Shorts", status.isPackageInstalled)
            PluginActionCategory.SUBSCRIPTIONS -> launchYouTubeUri("https://www.youtube.com/feed/subscriptions", "Opened YouTube Subscriptions", status.isPackageInstalled)
            PluginActionCategory.CHANNEL -> launchChannel(cleanQuery, status.isPackageInstalled)
        }

        toolHistoryDao.insertHistory(
            ToolHistoryEntity(
                toolType = HISTORY_TOOL_TYPE,
                title = "YouTube • ${action.label}",
                inputSummary = cleanQuery.ifBlank { action.label },
                outputContent = result.summary
            )
        )
        return result
    }

    suspend fun generateCreatorAssist(
        geminiAiEngine: GeminiAiEngine,
        mode: String,
        topicOrLink: String,
        settings: ZorvexSettingsState
    ): Result<String> {
        val videoId = extractYouTubeVideoId(topicOrLink)
        val prompt = buildString {
            appendLine("You are ZORVEX YouTube Plugin Assistant (${settings.language.displayName}).")
            appendLine("Task: $mode")
            if (videoId != null) {
                appendLine("Reference YouTube Video ID: $videoId (URL: https://www.youtube.com/watch?v=$videoId)")
            }
            appendLine("Topic / Input: $topicOrLink")
            appendLine("Provide crisp, high-impact, structured output ready for YouTube creators or viewers.")
        }
        return try {
            val out = geminiAiEngine.chatWithTools(prompt, emptyList(), settings) {}
            logStudioEvent("AI Creator • $mode", topicOrLink.take(100), out.text)
            Result.success(out.text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateSeoDraft(
        geminiAiEngine: GeminiAiEngine,
        topicOrNotes: String,
        settings: ZorvexSettingsState
    ): Result<Triple<String, String, List<String>>> {
        val schema = com.google.firebase.ai.type.Schema.obj(
            mapOf(
                "title" to com.google.firebase.ai.type.Schema.string("Click-worthy YouTube title under 95 chars"),
                "description" to com.google.firebase.ai.type.Schema.string("Full SEO YouTube description with chapters/CTA/hashtags"),
                "tags" to com.google.firebase.ai.type.Schema.array(
                    com.google.firebase.ai.type.Schema.string("YouTube search tag"),
                    description = "12-18 relevant YouTube tags"
                )
            )
        )
        return try {
            val raw = geminiAiEngine.generateStructuredJson(
                prompt = "Generate YouTube SEO title, rich description, and high-ranking tags in ${settings.language.displayName} for: $topicOrNotes",
                schema = schema,
                settings = settings
            )
            val obj = org.json.JSONObject(raw)
            val title = obj.optString("title").trim().take(100)
            val desc = obj.optString("description").trim()
            val arr = obj.optJSONArray("tags") ?: org.json.JSONArray()
            val tags = buildList {
                for (i in 0 until arr.length()) {
                    val t = arr.optString(i).trim()
                    if (t.isNotBlank()) add(t)
                }
            }
            Result.success(Triple(title, desc, tags))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateSrtCaptions(
        geminiAiEngine: GeminiAiEngine,
        scriptOrTopic: String,
        languageCode: String,
        settings: ZorvexSettingsState
    ): Result<String> {
        val prompt = buildString {
            appendLine("Convert or expand the following video topic/script into valid SubRip (.srt) timed captions.")
            appendLine("Language code: $languageCode")
            appendLine("Return ONLY valid .srt blocks starting at 1 with HH:MM:SS,mmm --> HH:MM:SS,mmm timestamps. No markdown fences.")
            appendLine("Input:")
            appendLine(scriptOrTopic)
        }
        return try {
            val out = geminiAiEngine.chatWithTools(prompt, emptyList(), settings) {}
            val cleaned = out.text.trim()
                .removePrefix("```srt")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            Result.success(cleaned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logStudioEvent(title: String, inputSummary: String, outputContent: String) {
        toolHistoryDao.insertHistory(
            ToolHistoryEntity(
                toolType = HISTORY_TOOL_TYPE,
                title = title,
                inputSummary = inputSummary.take(120),
                outputContent = outputContent
            )
        )
    }

    suspend fun clearHistory() {
        toolHistoryDao.clearByTool(HISTORY_TOOL_TYPE)
    }

    private fun launchHome(installed: Boolean): AppPluginResult {
        if (installed) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(YOUTUBE_PACKAGE)
            if (launchIntent != null) {
                return tryStartActivity(launchIntent, "Opened YouTube app.", usedFallback = false)
            }
        }
        return launchBrowserUri("https://www.youtube.com", "Opened YouTube in browser.")
    }

    private fun launchSearch(query: String, installed: Boolean): AppPluginResult {
        if (query.isBlank()) {
            return AppPluginResult(false, "Enter a search query for YouTube.")
        }
        if (installed) {
            val appSearch = Intent(Intent.ACTION_SEARCH).apply {
                setPackage(YOUTUBE_PACKAGE)
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(appSearch, "Searching YouTube for '$query'.", usedFallback = false).success) {
                return AppPluginResult(true, "Searching YouTube app for '$query'.")
            }
        }
        val encoded = Uri.encode(query)
        return launchYouTubeUri(
            url = "https://www.youtube.com/results?search_query=$encoded",
            successLabel = "Opened YouTube search for '$query'.",
            preferApp = installed
        )
    }

    private fun launchVideo(urlOrQuery: String, installed: Boolean): AppPluginResult {
        if (urlOrQuery.isBlank()) {
            return AppPluginResult(false, "Provide a YouTube video URL, Video ID, or search phrase.")
        }
        val videoId = extractYouTubeVideoId(urlOrQuery)
        if (videoId == null) {
            // Fall back cleanly to YouTube search when the user provides a title instead of a URL/ID
            return launchSearch(urlOrQuery, installed)
        }
        if (installed) {
            val vndIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId")).apply {
                setPackage(YOUTUBE_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(vndIntent, "Opening video $videoId in YouTube.", usedFallback = false).success) {
                return AppPluginResult(true, "Playing YouTube video ID '$videoId'.")
            }
        }
        return launchYouTubeUri(
            url = "https://www.youtube.com/watch?v=$videoId",
            successLabel = "Opened YouTube video '$videoId'.",
            preferApp = installed
        )
    }

    private fun launchChannel(channelOrHandle: String, installed: Boolean): AppPluginResult {
        val clean = channelOrHandle.trim()
        if (clean.isBlank()) return AppPluginResult(false, "Enter a channel name or @handle.")
        val url = when {
            clean.startsWith("http://") || clean.startsWith("https://") -> clean
            clean.startsWith("@") -> "https://www.youtube.com/$clean"
            else -> "https://www.youtube.com/@${clean.replace(" ", "")}"
        }
        return launchYouTubeUri(url, "Opened YouTube channel '$clean'.", installed)
    }

    private fun launchYouTubeUri(url: String, successLabel: String, preferApp: Boolean): AppPluginResult {
        if (preferApp) {
            val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(YOUTUBE_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val nativeRes = tryStartActivity(appIntent, successLabel, usedFallback = false)
            if (nativeRes.success) return nativeRes
        }
        return launchBrowserUri(url, "$successLabel (Browser fallback)")
    }

    private fun launchBrowserUri(url: String, successLabel: String): AppPluginResult {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStartActivity(browserIntent, successLabel, usedFallback = true)
    }

    private fun tryStartActivity(intent: Intent, successMessage: String, usedFallback: Boolean): AppPluginResult {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            AppPluginResult(success = true, summary = successMessage, usedFallbackBrowser = usedFallback)
        } catch (e: Exception) {
            Log.w(TAG, "Intent start failed: ${e.message}")
            AppPluginResult(success = false, summary = e.localizedMessage ?: "No app available to handle YouTube link.")
        }
    }
}
