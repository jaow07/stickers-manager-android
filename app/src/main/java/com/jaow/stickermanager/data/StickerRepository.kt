package com.jaow.stickermanager.data

import android.content.Context
import android.net.Uri
import com.jaow.stickermanager.util.ImageConverter
import com.jaow.stickermanager.util.ResizeMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class StickerRepository(private val context: Context) {

    private val rootDir: File = File(context.filesDir, "packs").apply { mkdirs() }
    private val indexFile: File = File(rootDir, "index.json")
    private val prefs = context.getSharedPreferences("sticker_manager_prefs", Context.MODE_PRIVATE)

    fun getSafFolderUri(): Uri? {
        val raw = prefs.getString("saf_folder_uri", null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    fun setSafFolderUri(uri: Uri?) {
        prefs.edit().apply {
            if (uri == null) remove("saf_folder_uri") else putString("saf_folder_uri", uri.toString())
        }.apply()
    }

    fun getPacks(): List<StickerPack> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val stickersArr = obj.optJSONArray("stickers") ?: JSONArray()
                    val stickers = buildList {
                        for (j in 0 until stickersArr.length()) {
                            val sObj = stickersArr.getJSONObject(j)
                            val emojisArr = sObj.optJSONArray("emojis") ?: JSONArray()
                            val emojis = buildList {
                                for (k in 0 until emojisArr.length()) {
                                    add(emojisArr.getString(k))
                                }
                            }.ifEmpty { listOf("😄") }
                            add(StickerItem(sObj.getString("fileName"), emojis))
                        }
                    }
                    add(
                        StickerPack(
                            identifier = obj.getString("identifier"),
                            name = obj.getString("name"),
                            publisher = obj.optString("publisher", "Stickers Manager"),
                            trayImageFile = obj.optString("trayImageFile", "tray.png"),
                            imageDataVersion = obj.optInt("imageDataVersion", 1),
                            stickers = stickers
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun getPack(identifier: String): StickerPack? = getPacks().firstOrNull { it.identifier == identifier }

    fun getPackDir(identifier: String): File = File(rootDir, identifier).apply { mkdirs() }

    fun getAssetFile(identifier: String, fileName: String): File? {
        if (identifier.contains("..") || identifier.contains("/") || fileName.contains("..") || fileName.contains("/")) {
            return null
        }
        val file = File(File(rootDir, identifier), fileName)
        return if (file.exists() && file.isFile) file else null
    }

    private fun savePacks(packs: List<StickerPack>) {
        val arr = JSONArray()
        for (p in packs) {
            val obj = JSONObject().apply {
                put("identifier", p.identifier)
                put("name", p.name)
                put("publisher", p.publisher)
                put("trayImageFile", p.trayImageFile)
                put("imageDataVersion", p.imageDataVersion)
                val sArr = JSONArray()
                for (s in p.stickers) {
                    sArr.put(JSONObject().apply {
                        put("fileName", s.fileName)
                        put("emojis", JSONArray(s.emojis))
                    })
                }
                put("stickers", sArr)
            }
            arr.put(obj)
        }
        indexFile.writeText(arr.toString(2))
    }

    fun createPack(name: String, publisher: String): StickerPack {
        val id = "pack_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val dir = getPackDir(id)
        File(dir, "tray.png").writeBytes(ImageConverter.createDefaultTrayBytes(name))
        val pack = StickerPack(
            identifier = id,
            name = name.trim().ifEmpty { "Novo Pack" },
            publisher = publisher.trim().ifEmpty { "Stickers Manager" },
            trayImageFile = "tray.png",
            imageDataVersion = 1,
            stickers = emptyList()
        )
        savePacks(getPacks() + pack)
        return pack
    }

    fun deletePack(identifier: String): Boolean {
        val packs = getPacks()
        val updated = packs.filterNot { it.identifier == identifier }
        if (updated.size == packs.size) return false
        File(rootDir, identifier).deleteRecursively()
        savePacks(updated)
        return true
    }

    fun addStickerFromUri(
        identifier: String,
        uri: Uri,
        mode: ResizeMode = ResizeMode.CONTAIN,
        emojis: List<String> = listOf("😄")
    ): StickerItem? {
        val packs = getPacks().toMutableList()
        val idx = packs.indexOfFirst { it.identifier == identifier }
        if (idx == -1) return null
        val pack = packs[idx]
        if (pack.stickers.size >= 30) return null

        val bytes = ImageConverter.toStickerWebpBytes(context, uri, mode) ?: return null
        val fileName = "st_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}.webp"
        val dir = getPackDir(identifier)
        File(dir, fileName).writeBytes(bytes)

        // Update tray icon from the first sticker so the pack looks polished
        if (pack.stickers.isEmpty()) {
            ImageConverter.decodeBitmap(context, uri)?.let { bmp ->
                File(dir, pack.trayImageFile).writeBytes(ImageConverter.toTrayPngBytes(bmp))
            }
        }

        val item = StickerItem(fileName = fileName, emojis = emojis)
        packs[idx] = pack.copy(
            stickers = pack.stickers + item,
            imageDataVersion = pack.imageDataVersion + 1
        )
        savePacks(packs)
        return item
    }

    fun deleteSticker(identifier: String, fileName: String): Boolean {
        val packs = getPacks().toMutableList()
        val idx = packs.indexOfFirst { it.identifier == identifier }
        if (idx == -1) return false
        val pack = packs[idx]
        val updatedStickers = pack.stickers.filterNot { it.fileName == fileName }
        if (updatedStickers.size == pack.stickers.size) return false

        File(getPackDir(identifier), fileName).delete()
        packs[idx] = pack.copy(
            stickers = updatedStickers,
            imageDataVersion = pack.imageDataVersion + 1
        )
        savePacks(packs)
        return true
    }

    fun renamePack(identifier: String, newName: String, newPublisher: String): Boolean {
        val packs = getPacks().toMutableList()
        val idx = packs.indexOfFirst { it.identifier == identifier }
        if (idx == -1) return false
        packs[idx] = packs[idx].copy(
            name = newName.trim().ifEmpty { packs[idx].name },
            publisher = newPublisher.trim().ifEmpty { packs[idx].publisher },
            imageDataVersion = packs[idx].imageDataVersion + 1
        )
        savePacks(packs)
        return true
    }
}
