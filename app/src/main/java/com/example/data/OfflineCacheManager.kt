package com.example.data

import android.content.Context
import com.example.model.CachedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class OfflineCacheManager(private val context: Context) {

    private val cacheDir = File(context.filesDir, "kiosk_cache").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    data class ProxiedResponse(
        val htmlOrBytes: ByteArray,
        val contentType: String,
        val isHtml: Boolean,
        val finalUrl: String
    )

    suspend fun cacheUrl(url: String, preferredTitle: String = ""): Result<CachedItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = normalizeUrl(url)
                val req = Request.Builder()
                    .url(normalized)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    )
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}: ${resp.message}")
                    }
                    val bodyBytes = resp.body?.bytes() ?: ByteArray(0)
                    val contentType = resp.header("Content-Type") ?: "text/html; charset=utf-8"
                    val isHtml = contentType.contains("text/html", ignoreCase = true)
                    val finalBytes = if (isHtml) {
                        val rawHtml = bodyBytes.toString(Charsets.UTF_8)
                        injectBaseAndGestureScript(rawHtml, normalized).toByteArray(Charsets.UTF_8)
                    } else {
                        bodyBytes
                    }

                    val targetFile = fileForUrl(normalized)
                    targetFile.writeBytes(finalBytes)

                    val title = preferredTitle.ifBlank {
                        if (isHtml) extractTitle(bodyBytes.toString(Charsets.UTF_8)) else normalized
                    }.ifBlank { normalized }

                    CachedItem(
                        url = normalized,
                        title = title,
                        sizeBytes = finalBytes.size.toLong(),
                        cachedAtEpochMs = System.currentTimeMillis(),
                        mimeType = contentType.substringBefore(";").trim()
                    )
                }
            }
        }

    suspend fun fetchForProxy(url: String): Result<ProxiedResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = normalizeUrl(url)
                val req = Request.Builder()
                    .url(normalized)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    )
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}")
                    }
                    val finalUrl = resp.request.url.toString()
                    val contentType = resp.header("Content-Type") ?: "text/html; charset=utf-8"
                    val isHtml = contentType.contains("text/html", ignoreCase = true)
                    val bytes = resp.body?.bytes() ?: ByteArray(0)
                    val processed = if (isHtml) {
                        injectBaseAndGestureScript(bytes.toString(Charsets.UTF_8), finalUrl)
                            .toByteArray(Charsets.UTF_8)
                    } else {
                        bytes
                    }
                    ProxiedResponse(
                        htmlOrBytes = processed,
                        contentType = contentType,
                        isHtml = isHtml,
                        finalUrl = finalUrl
                    )
                }
            }
        }

    fun getCachedHtml(url: String): String? {
        val file = fileForUrl(normalizeUrl(url))
        if (!file.exists()) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun deleteCachedUrl(url: String) {
        val file = fileForUrl(normalizeUrl(url))
        if (file.exists()) file.delete()
    }

    fun clearAllCache() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }

    private fun fileForUrl(url: String): File {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(cacheDir, "$hash.cache")
    }

    companion object {
        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            if (trimmed.startsWith("http://", true) ||
                trimmed.startsWith("https://", true) ||
                trimmed.startsWith("internal://", true) ||
                trimmed.startsWith("data:", true)
            ) {
                return trimmed
            }
            return "https://$trimmed"
        }

        private fun extractTitle(html: String): String {
            val match = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)
            return match?.groupValues?.getOrNull(1)
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.take(80)
                ?: ""
        }

        const val KIOSK_GESTURE_JS: String = """
(function() {
  if (window.__kioskGestureInstalled) return;
  window.__kioskGestureInstalled = true;
  var holdTimer = null;
  var tapTimes = [];
  function fireGesture() {
    try {
      if (window.KioskBridge && typeof window.KioskBridge.onMenuGesture === 'function') {
        window.KioskBridge.onMenuGesture();
      }
      if (window.parent && window.parent !== window) {
        window.parent.postMessage({ type: 'KIOSK_MENU_GESTURE' }, '*');
      }
    } catch (e) {}
  }
  function startHold() {
    clearTimeout(holdTimer);
    holdTimer = setTimeout(function() {
      fireGesture();
    }, 1000);
  }
  function cancelHold() {
    clearTimeout(holdTimer);
    holdTimer = null;
  }
  function registerTap() {
    var now = Date.now();
    tapTimes = tapTimes.filter(function(t) { return now - t < 650; });
    tapTimes.push(now);
    if (tapTimes.length >= 3) {
      tapTimes = [];
      cancelHold();
      fireGesture();
    }
  }
  document.addEventListener('pointerdown', function() { startHold(); }, { passive: true, capture: true });
  document.addEventListener('pointerup', function() { cancelHold(); registerTap(); }, { passive: true, capture: true });
  document.addEventListener('pointercancel', cancelHold, { passive: true, capture: true });
  document.addEventListener('pointermove', function(e) {
    if (Math.abs(e.movementX || 0) > 12 || Math.abs(e.movementY || 0) > 12) cancelHold();
  }, { passive: true, capture: true });
})();
"""

        fun injectBaseAndGestureScript(rawHtml: String, baseUrl: String): String {
            var html = rawHtml
            // Remove frame-blocking meta CSP if present
            html = html.replace(
                Regex("<meta[^>]*http-equiv\\s*=\\s*[\"']?Content-Security-Policy[\"']?[^>]*>", RegexOption.IGNORE_CASE),
                ""
            )
            val safeBase = baseUrl.replace("\"", "&quot;")
            val baseTag = "<base href=\"$safeBase\" />"
            val scriptTag = "<script>$KIOSK_GESTURE_JS</script>"

            html = if (html.contains("<head", ignoreCase = true)) {
                html.replaceFirst(Regex("<head([^>]*)>", RegexOption.IGNORE_CASE), "<head$1>\n$baseTag")
            } else {
                "$baseTag\n$html"
            }

            html = if (html.contains("</body>", ignoreCase = true)) {
                html.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "$scriptTag\n</body>")
            } else {
                "$html\n$scriptTag"
            }
            return html
        }
    }
}
