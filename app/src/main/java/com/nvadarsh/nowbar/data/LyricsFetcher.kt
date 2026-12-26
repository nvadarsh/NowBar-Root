package com.nvadarsh.nowbar.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class LyricLine(val timeMs: Long, val text: String)

object LyricsFetcher {
    private val cache = mutableMapOf<String, List<LyricLine>>()
    private val lrcRegex = Regex("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})](.*)")

    suspend fun fetchSyncedLyrics(artist: String, title: String): List<LyricLine> =
        withContext(Dispatchers.IO) {
            val key = "$artist|$title".lowercase()
            cache[key]?.let { return@withContext it }
            try {
                val encArtist = URLEncoder.encode(artist, "UTF-8")
                val encTitle = URLEncoder.encode(title, "UTF-8")
                val url = URL("https://lrclib.net/api/get?artist_name=$encArtist&track_name=$encTitle")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", "NowBarRoot/2.0 (https://github.com/nvadarsh)")
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val synced = json.optString("syncedLyrics", "")
                    val parsed = parseLrc(synced)
                    cache[key] = parsed
                    return@withContext parsed
                }
            } catch (_: Exception) { }
            emptyList()
        }

    fun getCurrentLine(lines: List<LyricLine>, positionMs: Long): String {
        if (lines.isEmpty()) return ""
        return lines.lastOrNull { it.timeMs <= positionMs }?.text?.trim().orEmpty()
    }

    private fun parseLrc(raw: String): List<LyricLine> {
        return raw.lineSequence().mapNotNull { line ->
            val match = lrcRegex.find(line) ?: return@mapNotNull null
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracRaw = match.groupValues[3]
            val ms = if (fracRaw.length == 2) fracRaw.toLong() * 10 else fracRaw.toLong()
            val text = match.groupValues[4].trim()
            if (text.isBlank()) null else LyricLine(min * 60_000 + sec * 1_000 + ms, text)
        }.sortedBy { it.timeMs }.toList()
    }
}
