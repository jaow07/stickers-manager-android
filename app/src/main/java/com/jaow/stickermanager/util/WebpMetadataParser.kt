package com.jaow.stickermanager.util

import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class StickerExifMetadata(
    val packId: String,
    val packName: String,
    val publisher: String,
    val emojis: List<String> = emptyList()
)

object WebpMetadataParser {

    private val KEY_BYTES = "sticker-pack-".toByteArray(Charsets.UTF_8)

    fun parse(bytes: ByteArray): StickerExifMetadata? {
        if (bytes.isEmpty()) return null
        // 1) Try proper RIFF EXIF chunk walk if full WebP header is present
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            var pos = 12
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            while (pos + 8 <= bytes.size) {
                val tag = String(bytes, pos, 4, Charsets.US_ASCII)
                val size = bb.getInt(pos + 4)
                if (size < 0 || pos + 8 + size > bytes.size) break
                if (tag == "EXIF") {
                    val payload = bytes.copyOfRange(pos + 8, pos + 8 + size)
                    parseJsonFromPayload(payload)?.let { return it }
                }
                pos += 8 + size + (size and 1)
            }
        }
        // 2) Fallback: scan directly for embedded JSON (works seamlessly on tail slices too)
        return parseJsonFromPayload(bytes)
    }

    private fun parseJsonFromPayload(bytes: ByteArray): StickerExifMetadata? {
        val keyIdx = indexOf(bytes, KEY_BYTES)
        if (keyIdx == -1) return null

        // Walk backward to nearest '{'
        var start = keyIdx
        while (start >= 0 && bytes[start] != '{'.code.toByte()) {
            start--
        }
        if (start < 0) return null

        // Walk forward matching braces (respecting quoted strings)
        var depth = 0
        var inString = false
        var escape = false
        var end = -1
        for (i in start until bytes.size) {
            val b = bytes[i].toInt() and 0xFF
            if (inString) {
                if (escape) {
                    escape = false
                } else if (b == '\\'.code) {
                    escape = true
                } else if (b == '"'.code) {
                    inString = false
                }
            } else {
                when (b) {
                    '"'.code -> inString = true
                    '{'.code -> depth++
                    '}'.code -> {
                        depth--
                        if (depth == 0) {
                            end = i
                            break
                        }
                    }
                }
            }
        }
        if (end <= start) return null

        val jsonStr = runCatching {
            String(bytes, start, end - start + 1, Charsets.UTF_8)
        }.getOrNull() ?: return null

        return runCatching {
            val obj = JSONObject(jsonStr)
            val id = cleanText(obj.optString("sticker-pack-id", ""))
            val rawName = cleanText(obj.optString("sticker-pack-name", ""))
            val publisher = cleanText(obj.optString("sticker-pack-publisher", ""))
            val emojisArr = obj.optJSONArray("emojis")
            val emojis = buildList {
                if (emojisArr != null) {
                    for (i in 0 until emojisArr.length()) {
                        val e = emojisArr.optString(i, "").trim()
                        if (e.isNotEmpty()) add(e)
                    }
                }
            }
            if (id.isEmpty() && rawName.isEmpty() && publisher.isEmpty()) return null
            val displayName = when {
                rawName.isNotEmpty() -> rawName
                publisher.isNotEmpty() -> publisher
                id.isNotEmpty() -> "Pack ${id.take(6)}"
                else -> return null
            }
            StickerExifMetadata(
                packId = id.ifEmpty { displayName.lowercase() },
                packName = displayName,
                publisher = publisher.ifEmpty { "WhatsApp" },
                emojis = emojis
            )
        }.getOrNull()
    }

    private fun cleanText(raw: String): String {
        return raw.replace('\n', ' ')
            .replace('\r', ' ')
            .replace('\t', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        val limit = haystack.size - needle.size
        outer@ for (i in 0..limit) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
