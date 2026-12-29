package com.example.plugins

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class YouTubeCategoryOption(
    val id: String,
    val label: String
)

val YOUTUBE_VIDEO_CATEGORIES = listOf(
    YouTubeCategoryOption("22", "People & Blogs"),
    YouTubeCategoryOption("28", "Science & Technology"),
    YouTubeCategoryOption("27", "Education"),
    YouTubeCategoryOption("24", "Entertainment"),
    YouTubeCategoryOption("20", "Gaming"),
    YouTubeCategoryOption("10", "Music"),
    YouTubeCategoryOption("26", "Howto & Style"),
    YouTubeCategoryOption("25", "News & Politics"),
    YouTubeCategoryOption("1", "Film & Animation"),
    YouTubeCategoryOption("17", "Sports")
)

data class YouTubeChannelInfo(
    val channelId: String,
    val title: String,
    val customUrl: String,
    val subscriberCount: String,
    val videoCount: String,
    val uploadsPlaylistId: String,
    val thumbnailUrl: String
)

data class YouTubeVideoDetails(
    val videoId: String,
    val title: String,
    val description: String,
    val tags: List<String>,
    val categoryId: String,
    val privacyStatus: String,
    val embeddable: Boolean,
    val license: String,
    val publicStatsViewable: Boolean,
    val madeForKids: Boolean,
    val defaultLanguage: String,
    val defaultAudioLanguage: String,
    val publishAt: String,
    val publishedAt: String,
    val thumbnailUrl: String,
    val viewCount: String,
    val likeCount: String,
    val commentCount: String
)

data class YouTubeCaptionTrack(
    val captionId: String,
    val videoId: String,
    val language: String,
    val name: String,
    val isDraft: Boolean,
    val trackKind: String,
    val status: String
)

data class YouTubeVideoUploadSpec(
    val title: String,
    val description: String,
    val tags: List<String>,
    val categoryId: String = "22",
    val privacyStatus: String = "private",
    val madeForKids: Boolean = false,
    val embeddable: Boolean = true,
    val publicStatsViewable: Boolean = true,
    val license: String = "youtube",
    val defaultLanguage: String = "",
    val defaultAudioLanguage: String = "",
    val publishAt: String = ""
)

data class YouTubeVideoUpdateSpec(
    val videoId: String,
    val title: String,
    val description: String,
    val tags: List<String>,
    val categoryId: String,
    val privacyStatus: String,
    val madeForKids: Boolean,
    val embeddable: Boolean,
    val publicStatsViewable: Boolean,
    val license: String,
    val defaultLanguage: String = "",
    val defaultAudioLanguage: String = "",
    val publishAt: String = ""
)

class YouTubeUnauthorizedException(message: String) : IOException(message)

class YouTubeDataApiClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    suspend fun fetchMyChannelAndVideos(
        accessToken: String,
        maxResults: Int = 20
    ): Result<Pair<YouTubeChannelInfo, List<YouTubeVideoDetails>>> = withContext(Dispatchers.IO) {
        try {
            val channelUrl = "https://www.googleapis.com/youtube/v3/channels?part=snippet,contentDetails,statistics&mine=true"
            val chJson = executeJsonRequest(
                Request.Builder()
                    .url(channelUrl)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
            )
            val items = chJson.optJSONArray("items")
            if (items == null || items.length() == 0) {
                return@withContext Result.failure(IllegalStateException("No YouTube channel found for this Google account."))
            }
            val chObj = items.getJSONObject(0)
            val snippet = chObj.optJSONObject("snippet") ?: JSONObject()
            val stats = chObj.optJSONObject("statistics") ?: JSONObject()
            val relatedPlaylists = chObj.optJSONObject("contentDetails")?.optJSONObject("relatedPlaylists") ?: JSONObject()
            val uploadsId = relatedPlaylists.optString("uploads")
            val channelThumb = snippet.optJSONObject("thumbnails")
                ?.optJSONObject("medium")?.optString("url")
                ?: snippet.optJSONObject("thumbnails")?.optJSONObject("default")?.optString("url").orEmpty()

            val channel = YouTubeChannelInfo(
                channelId = chObj.optString("id"),
                title = snippet.optString("title", "YouTube Channel"),
                customUrl = snippet.optString("customUrl"),
                subscriberCount = stats.optString("subscriberCount", "0"),
                videoCount = stats.optString("videoCount", "0"),
                uploadsPlaylistId = uploadsId,
                thumbnailUrl = channelThumb
            )

            if (uploadsId.isBlank()) {
                return@withContext Result.success(channel to emptyList())
            }

            val plUrl = "https://www.googleapis.com/youtube/v3/playlistItems?part=contentDetails&playlistId=$uploadsId&maxResults=${maxResults.coerceIn(1, 50)}"
            val plJson = executeJsonRequest(
                Request.Builder()
                    .url(plUrl)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
            )
            val plItems = plJson.optJSONArray("items") ?: JSONArray()
            val videoIds = buildList {
                for (i in 0 until plItems.length()) {
                    val vid = plItems.getJSONObject(i).optJSONObject("contentDetails")?.optString("videoId").orEmpty()
                    if (vid.isNotBlank()) add(vid)
                }
            }
            if (videoIds.isEmpty()) {
                return@withContext Result.success(channel to emptyList())
            }
            val videos = fetchVideosByIds(accessToken, videoIds).getOrThrow()
            Result.success(channel to videos)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchVideosByIds(
        accessToken: String,
        videoIds: List<String>
    ): Result<List<YouTubeVideoDetails>> = withContext(Dispatchers.IO) {
        if (videoIds.isEmpty()) return@withContext Result.success(emptyList())
        try {
            val joined = Uri.encode(videoIds.joinToString(","))
            val url = "https://www.googleapis.com/youtube/v3/videos?part=snippet,status,statistics&id=$joined"
            val json = executeJsonRequest(
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
            )
            val items = json.optJSONArray("items") ?: JSONArray()
            val parsed = buildList {
                for (i in 0 until items.length()) {
                    add(parseVideoDetails(items.getJSONObject(i)))
                }
            }
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadVideoResumable(
        accessToken: String,
        videoUri: Uri,
        spec: YouTubeVideoUploadSpec,
        thumbnailUri: Uri? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<YouTubeVideoDetails> = withContext(Dispatchers.IO) {
        try {
            if (spec.title.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Video title is required."))
            }
            val mimeType = context.contentResolver.getType(videoUri) ?: "video/mp4"
            val totalBytes = queryFileSize(videoUri)
            if (totalBytes <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Selected video file could not be read."))
            }

            val metadataJson = buildVideoMetadataJson(
                videoId = null,
                title = spec.title,
                description = spec.description,
                tags = spec.tags,
                categoryId = spec.categoryId,
                privacyStatus = spec.privacyStatus,
                madeForKids = spec.madeForKids,
                embeddable = spec.embeddable,
                publicStatsViewable = spec.publicStatsViewable,
                license = spec.license,
                defaultLanguage = spec.defaultLanguage,
                defaultAudioLanguage = spec.defaultAudioLanguage,
                publishAt = spec.publishAt
            ).toString()

            val initReq = Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
                .header("Authorization", "Bearer $accessToken")
                .header("X-Upload-Content-Length", totalBytes.toString())
                .header("X-Upload-Content-Type", mimeType)
                .post(metadataJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()

            val uploadSessionUrl = client.newCall(initReq).execute().use { resp ->
                if (resp.code == 401) throw YouTubeUnauthorizedException("YouTube OAuth session expired. Please reconnect.")
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    throw IOException(extractGoogleApiError(resp.code, err))
                }
                resp.header("Location")
                    ?: throw IOException("YouTube resumable upload URL was not returned.")
            }

            val streamingBody = object : RequestBody() {
                override fun contentType(): MediaType = mimeType.toMediaType()
                override fun contentLength(): Long = totalBytes
                override fun writeTo(sink: BufferedSink) {
                    val buffer = ByteArray(256 * 1024)
                    var sent = 0L
                    context.contentResolver.openInputStream(videoUri)?.use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            sink.write(buffer, 0, read)
                            sent += read
                            onProgress((sent.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.96f))
                        }
                    } ?: throw IOException("Unable to open selected video stream.")
                }
            }

            val uploadReq = Request.Builder()
                .url(uploadSessionUrl)
                .header("Authorization", "Bearer $accessToken")
                .put(streamingBody)
                .build()

            val uploadedJson = executeJsonRequest(uploadReq)
            val createdVideo = parseVideoDetails(uploadedJson)

            if (thumbnailUri != null) {
                setThumbnail(accessToken, createdVideo.videoId, thumbnailUri)
            }
            onProgress(1f)
            Result.success(createdVideo)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateVideoMetadataAndSettings(
        accessToken: String,
        spec: YouTubeVideoUpdateSpec
    ): Result<YouTubeVideoDetails> = withContext(Dispatchers.IO) {
        try {
            if (spec.videoId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Video ID is required."))
            }
            val payload = buildVideoMetadataJson(
                videoId = spec.videoId,
                title = spec.title,
                description = spec.description,
                tags = spec.tags,
                categoryId = spec.categoryId,
                privacyStatus = spec.privacyStatus,
                madeForKids = spec.madeForKids,
                embeddable = spec.embeddable,
                publicStatsViewable = spec.publicStatsViewable,
                license = spec.license,
                defaultLanguage = spec.defaultLanguage,
                defaultAudioLanguage = spec.defaultAudioLanguage,
                publishAt = spec.publishAt
            ).toString()

            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/videos?part=snippet,status")
                .header("Authorization", "Bearer $accessToken")
                .put(payload.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()

            val json = executeJsonRequest(req)
            Result.success(parseVideoDetails(json))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setThumbnail(
        accessToken: String,
        videoId: String,
        imageUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val mimeType = context.contentResolver.getType(imageUri) ?: "image/jpeg"
            val bytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IOException("Unable to read thumbnail image."))
            val req = Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=${Uri.encode(videoId)}&uploadType=media")
                .header("Authorization", "Bearer $accessToken")
                .post(bytes.toRequestBody(mimeType.toMediaType()))
                .build()
            val json = executeJsonRequest(req)
            val thumbUrl = json.optJSONArray("items")?.optJSONObject(0)
                ?.optJSONObject("high")?.optString("url").orEmpty()
            Result.success(thumbUrl.ifBlank { "Thumbnail updated for $videoId" })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(accessToken: String, videoId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/videos?id=${Uri.encode(videoId)}")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw YouTubeUnauthorizedException("YouTube OAuth session expired.")
                if (!resp.isSuccessful) {
                    throw IOException(extractGoogleApiError(resp.code, resp.body?.string().orEmpty()))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun listCaptions(
        accessToken: String,
        videoId: String
    ): Result<List<YouTubeCaptionTrack>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/captions?part=snippet&videoId=${Uri.encode(videoId)}")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val json = executeJsonRequest(req)
            val items = json.optJSONArray("items") ?: JSONArray()
            val list = buildList {
                for (i in 0 until items.length()) {
                    add(parseCaptionTrack(items.getJSONObject(i)))
                }
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadCaption(
        accessToken: String,
        videoId: String,
        language: String,
        name: String,
        isDraft: Boolean,
        captionContent: String
    ): Result<YouTubeCaptionTrack> = withContext(Dispatchers.IO) {
        try {
            if (captionContent.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Caption SRT/VTT text cannot be empty."))
            }
            val metadataJson = JSONObject().put(
                "snippet",
                JSONObject()
                    .put("videoId", videoId)
                    .put("language", language.trim().ifBlank { "en" })
                    .put("name", name.trim().ifBlank { "ZORVEX Captions" })
                    .put("isDraft", isDraft)
            ).toString()

            val multipart = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .addPart(captionContent.toRequestBody("text/plain; charset=UTF-8".toMediaType()))
                .build()

            val req = Request.Builder()
                .url("https://www.googleapis.com/upload/youtube/v3/captions?uploadType=multipart&part=snippet")
                .header("Authorization", "Bearer $accessToken")
                .post(multipart)
                .build()

            val json = executeJsonRequest(req)
            Result.success(parseCaptionTrack(json))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCaption(
        accessToken: String,
        captionId: String,
        videoId: String,
        language: String,
        name: String,
        isDraft: Boolean,
        newCaptionContent: String? = null
    ): Result<YouTubeCaptionTrack> = withContext(Dispatchers.IO) {
        try {
            val metadataJson = JSONObject()
                .put("id", captionId)
                .put(
                    "snippet",
                    JSONObject()
                        .put("videoId", videoId)
                        .put("language", language.trim().ifBlank { "en" })
                        .put("name", name.trim())
                        .put("isDraft", isDraft)
                ).toString()

            val req = if (!newCaptionContent.isNullOrBlank()) {
                val multipart = MultipartBody.Builder()
                    .setType("multipart/related".toMediaType())
                    .addPart(metadataJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                    .addPart(newCaptionContent.toRequestBody("text/plain; charset=UTF-8".toMediaType()))
                    .build()
                Request.Builder()
                    .url("https://www.googleapis.com/upload/youtube/v3/captions?uploadType=multipart&part=snippet")
                    .header("Authorization", "Bearer $accessToken")
                    .put(multipart)
                    .build()
            } else {
                Request.Builder()
                    .url("https://www.googleapis.com/youtube/v3/captions?part=snippet")
                    .header("Authorization", "Bearer $accessToken")
                    .put(metadataJson.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                    .build()
            }

            val json = executeJsonRequest(req)
            Result.success(parseCaptionTrack(json))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadCaption(
        accessToken: String,
        captionId: String,
        format: String = "srt"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/captions/${Uri.encode(captionId)}?tfmt=${Uri.encode(format)}")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw YouTubeUnauthorizedException("YouTube OAuth session expired.")
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException(extractGoogleApiError(resp.code, bodyStr))
                Result.success(bodyStr)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCaption(accessToken: String, captionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/youtube/v3/captions?id=${Uri.encode(captionId)}")
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw YouTubeUnauthorizedException("YouTube OAuth session expired.")
                if (!resp.isSuccessful) {
                    throw IOException(extractGoogleApiError(resp.code, resp.body?.string().orEmpty()))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildVideoMetadataJson(
        videoId: String?,
        title: String,
        description: String,
        tags: List<String>,
        categoryId: String,
        privacyStatus: String,
        madeForKids: Boolean,
        embeddable: Boolean,
        publicStatsViewable: Boolean,
        license: String,
        defaultLanguage: String,
        defaultAudioLanguage: String,
        publishAt: String
    ): JSONObject {
        val snippet = JSONObject()
            .put("title", title.trim().take(100))
            .put("description", description.trim().take(5000))
            .put("categoryId", categoryId.ifBlank { "22" })
        val cleanTags = tags.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanTags.isNotEmpty()) {
            snippet.put("tags", JSONArray(cleanTags))
        }
        if (defaultLanguage.isNotBlank()) {
            snippet.put("defaultLanguage", defaultLanguage.trim())
        }
        if (defaultAudioLanguage.isNotBlank()) {
            snippet.put("defaultAudioLanguage", defaultAudioLanguage.trim())
        }

        val status = JSONObject()
            .put("privacyStatus", privacyStatus.lowercase().ifBlank { "private" })
            .put("embeddable", embeddable)
            .put("license", if (license == "creativeCommon") "creativeCommon" else "youtube")
            .put("publicStatsViewable", publicStatsViewable)
            .put("selfDeclaredMadeForKids", madeForKids)
        if (privacyStatus.equals("private", ignoreCase = true) && publishAt.isNotBlank()) {
            status.put("publishAt", publishAt.trim())
        }

        val root = JSONObject()
            .put("snippet", snippet)
            .put("status", status)
        if (!videoId.isNullOrBlank()) {
            root.put("id", videoId)
        }
        return root
    }

    private fun parseVideoDetails(obj: JSONObject): YouTubeVideoDetails {
        val snippet = obj.optJSONObject("snippet") ?: JSONObject()
        val status = obj.optJSONObject("status") ?: JSONObject()
        val stats = obj.optJSONObject("statistics") ?: JSONObject()
        val tagsArr = snippet.optJSONArray("tags") ?: JSONArray()
        val tags = buildList {
            for (i in 0 until tagsArr.length()) {
                val t = tagsArr.optString(i)
                if (t.isNotBlank()) add(t)
            }
        }
        val thumbs = snippet.optJSONObject("thumbnails")
        val thumbUrl = thumbs?.optJSONObject("high")?.optString("url")
            ?: thumbs?.optJSONObject("medium")?.optString("url")
            ?: thumbs?.optJSONObject("default")?.optString("url").orEmpty()

        return YouTubeVideoDetails(
            videoId = obj.optString("id"),
            title = snippet.optString("title"),
            description = snippet.optString("description"),
            tags = tags,
            categoryId = snippet.optString("categoryId", "22"),
            privacyStatus = status.optString("privacyStatus", "private"),
            embeddable = status.optBoolean("embeddable", true),
            license = status.optString("license", "youtube"),
            publicStatsViewable = status.optBoolean("publicStatsViewable", true),
            madeForKids = status.optBoolean("selfDeclaredMadeForKids", false),
            defaultLanguage = snippet.optString("defaultLanguage"),
            defaultAudioLanguage = snippet.optString("defaultAudioLanguage"),
            publishAt = status.optString("publishAt"),
            publishedAt = snippet.optString("publishedAt"),
            thumbnailUrl = thumbUrl,
            viewCount = stats.optString("viewCount", "0"),
            likeCount = stats.optString("likeCount", "0"),
            commentCount = stats.optString("commentCount", "0")
        )
    }

    private fun parseCaptionTrack(obj: JSONObject): YouTubeCaptionTrack {
        val snippet = obj.optJSONObject("snippet") ?: JSONObject()
        return YouTubeCaptionTrack(
            captionId = obj.optString("id"),
            videoId = snippet.optString("videoId"),
            language = snippet.optString("language", "en"),
            name = snippet.optString("name", "Caption"),
            isDraft = snippet.optBoolean("isDraft", false),
            trackKind = snippet.optString("trackKind", "standard"),
            status = snippet.optString("status", "serving")
        )
    }

    private fun executeJsonRequest(request: Request): JSONObject {
        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 401) {
                throw YouTubeUnauthorizedException("YouTube OAuth token expired or revoked. Please reconnect.")
            }
            if (!resp.isSuccessful) {
                throw IOException(extractGoogleApiError(resp.code, raw))
            }
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }

    private fun extractGoogleApiError(code: Int, rawBody: String): String {
        return try {
            val errObj = JSONObject(rawBody).optJSONObject("error")
            val msg = errObj?.optString("message").orEmpty()
            if (msg.isNotBlank()) "YouTube API ($code): $msg" else "YouTube API HTTP $code"
        } catch (_: Exception) {
            "YouTube API HTTP $code"
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0) {
                    val size = cursor.getLong(idx)
                    if (size > 0L) return size
                }
            }
        }
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            if (afd.length > 0L) return afd.length
        }
        return -1L
    }
}
