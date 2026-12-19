package com.jaow.stickermanager.data

import android.content.Context
import com.jaow.stickermanager.util.StickerExifMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CachedMetaEntry(
    val sizeBytes: Long,
    val lastModified: Long,
    val meta: StickerExifMetadata?
)

class WaMetadataCache(context: Context) {

    private val file = File(context.filesDir, "wa_meta_cache.json")
    private val map = HashMap<String, CachedMetaEntry>()

    @Synchronized
    fun load() {
        map.clear()
        if (!file.exists()) return
        runCatching {
            val root = JSONObject(file.readText())
            val keys = root.keys()
            while (keys.hasNext()) {
                val path = keys.next()
                val obj = root.getJSONObject(path)
                val size = obj.optLong("s", 0L)
                val mtime = obj.optLong("m", 0L)
                val hasMeta = obj.optBoolean("h", false)
                val meta = if (hasMeta) {
                    val eArr = obj.optJSONArray("e")
                    val emojis = buildList {
                        if (eArr != null) {
                            for (i in 0 until eArr.length()) {
                                val v = eArr.optString(i, "")
                                if (v.isNotEmpty()) add(v)
                            }
                        }
                    }
                    StickerExifMetadata(
                        packId = obj.optString("id", ""),
                        packName = obj.optString("n", ""),
                        publisher = obj.optString("p", "WhatsApp"),
                        emojis = emojis
                    )
                } else {
                    null
                }
                map[path] = CachedMetaEntry(size, mtime, meta)
            }
        }
    }

    @Synchronized
    fun get(path: String, sizeBytes: Long, lastModified: Long): Pair<Boolean, StickerExifMetadata?> {
        val entry = map[path] ?: return false to null
        if (entry.sizeBytes != sizeBytes || entry.lastModified != lastModified) {
            return false to null
        }
        return true to entry.meta
    }

    @Synchronized
    fun put(path: String, sizeBytes: Long, lastModified: Long, meta: StickerExifMetadata?) {
        map[path] = CachedMetaEntry(sizeBytes, lastModified, meta)
    }

    @Synchronized
    fun save() {
        runCatching {
            val root = JSONObject()
            for ((path, entry) in map) {
                val obj = JSONObject().apply {
                    put("s", entry.sizeBytes)
                    put("m", entry.lastModified)
                    if (entry.meta != null) {
                        put("h", true)
                        put("id", entry.meta.packId)
                        put("n", entry.meta.packName)
                        put("p", entry.meta.publisher)
                        put("e", JSONArray(entry.meta.emojis))
                    } else {
                        put("h", false)
                    }
                }
                root.put(path, obj)
            }
            file.writeText(root.toString())
        }
    }
}
