package com.example.qr

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.PairedSlaveDevice
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID

object QrUtils {

    fun buildSlavePairUri(
        baseUrl: String,
        deviceId: String,
        deviceName: String,
        token: String
    ): String {
        val encUrl = URLEncoder.encode(baseUrl.trimEnd('/'), "UTF-8")
        val encId = URLEncoder.encode(deviceId, "UTF-8")
        val encName = URLEncoder.encode(deviceName, "UTF-8")
        val encToken = URLEncoder.encode(token, "UTF-8")
        return "kioskpro://pair?url=$encUrl&id=$encId&name=$encName&token=$encToken"
    }

    fun parseSlavePairPayload(rawInput: String): PairedSlaveDevice? {
        val raw = rawInput.trim()
        if (raw.isBlank()) return null

        // 1. Custom kioskpro://pair?... URI
        if (raw.startsWith("kioskpro://", ignoreCase = true)) {
            val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
            val url = uri.getQueryParameter("url")?.trim()?.trimEnd('/') ?: return null
            if (url.isBlank()) return null
            val id = uri.getQueryParameter("id").orEmpty().ifBlank { UUID.randomUUID().toString().take(8) }
            val name = uri.getQueryParameter("name").orEmpty().ifBlank { url.removePrefix("http://").removePrefix("https://") }
            val token = uri.getQueryParameter("token").orEmpty()
            return PairedSlaveDevice(id = id, name = name, baseUrl = normalizeBaseUrl(url), token = token)
        }

        // 2. JSON payload
        if (raw.startsWith("{")) {
            return runCatching {
                val obj = JSONObject(raw)
                val url = obj.optString("url").trim().trimEnd('/')
                if (url.isBlank()) return null
                PairedSlaveDevice(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                    name = obj.optString("name").ifBlank { url },
                    baseUrl = normalizeBaseUrl(url),
                    token = obj.optString("token", "")
                )
            }.getOrNull()
        }

        // 3. Plain HTTP URL or host:port
        val normalized = normalizeBaseUrl(raw)
        val cleanHost = normalized.removePrefix("http://").removePrefix("https://").substringBefore("/")
        if (cleanHost.isBlank()) return null
        return PairedSlaveDevice(
            id = UUID.randomUUID().toString().take(8).uppercase(),
            name = "Слейв $cleanHost",
            baseUrl = normalized.trimEnd('/'),
            token = ""
        )
    }

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val uri = runCatching { Uri.parse(withScheme) }.getOrNull()
        val host = uri?.host
        val port = uri?.port ?: -1
        return if (!host.isNullOrBlank()) {
            val scheme = uri.scheme ?: "http"
            if (port > 0) "$scheme://$host:$port" else "$scheme://$host"
        } else {
            withScheme
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): ImageBitmap? {
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 2
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val dark = Color.parseColor("#070B14")
            val light = Color.WHITE
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) dark else light
                }
            }
            bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            bmp.asImageBitmap()
        }.getOrNull()
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))
            MultiFormatReader().decode(binary, hints).text
        }.getOrNull()
    }

    @Suppress("unused")
    private fun decodeUrlParam(s: String): String =
        runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
}
