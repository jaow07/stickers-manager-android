package com.jaow.stickermanager.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.jaow.stickermanager.data.StickerPack
import com.jaow.stickermanager.data.StickerRepository
import com.jaow.stickermanager.data.WaPackGroup
import com.jaow.stickermanager.shizuku.ShizukuManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportHelper {

    fun saveBytesToDownloads(
        context: Context,
        displayName: String,
        mimeType: String,
        bytes: ByteArray,
        subFolder: String = "StickersManager"
    ): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$subFolder")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Downloads/$subFolder/$displayName"
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    subFolder
                ).apply { mkdirs() }
                val outFile = File(dir, displayName)
                FileOutputStream(outFile).use { it.write(bytes) }
                outFile.absolutePath
            }
        }.getOrNull()
    }

    fun exportPackSticker(
        context: Context,
        repo: StickerRepository,
        pack: StickerPack,
        fileName: String,
        asPng: Boolean
    ): String? {
        val file = repo.getAssetFile(pack.identifier, fileName) ?: return null
        val safePack = pack.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifEmpty { "pack" }
        val base = fileName.substringBeforeLast('.')
        return if (asPng) {
            val pngBytes = ImageConverter.toPngBytes(context, Uri.fromFile(file)) ?: return null
            saveBytesToDownloads(context, "${safePack}_${base}.png", "image/png", pngBytes)
        } else {
            saveBytesToDownloads(context, "${safePack}_${base}.webp", "image/webp", file.readBytes())
        }
    }

    fun exportStandaloneSticker(
        context: Context,
        uri: Uri,
        originalName: String,
        asPng: Boolean
    ): String? {
        val base = originalName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_-]"), "_").ifEmpty { "sticker" }
        return if (asPng) {
            val pngBytes = ImageConverter.toPngBytes(context, uri) ?: return null
            saveBytesToDownloads(context, "${base}.png", "image/png", pngBytes)
        } else {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            saveBytesToDownloads(context, "${base}.webp", "image/webp", rawBytes)
        }
    }

    fun exportPackAsZip(context: Context, repo: StickerRepository, pack: StickerPack): String? {
        val safePack = pack.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifEmpty { pack.identifier }
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            val tray = repo.getAssetFile(pack.identifier, pack.trayImageFile)
            if (tray != null) {
                zip.putNextEntry(ZipEntry(pack.trayImageFile))
                zip.write(tray.readBytes())
                zip.closeEntry()
            }
            for (s in pack.stickers) {
                val f = repo.getAssetFile(pack.identifier, s.fileName) ?: continue
                zip.putNextEntry(ZipEntry(s.fileName))
                zip.write(f.readBytes())
                zip.closeEntry()
            }
        }
        return saveBytesToDownloads(
            context,
            "${safePack}_${pack.stickers.size}fig.zip",
            "application/zip",
            baos.toByteArray()
        )
    }

    fun exportWaPackAsZip(
        context: Context,
        shizukuManager: ShizukuManager,
        group: WaPackGroup
    ): String? {
        val safePack = group.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifEmpty { "whatsapp_pack" }
        val baos = ByteArrayOutputStream()
        var added = 0
        ZipOutputStream(baos).use { zip ->
            for (s in group.stickers) {
                val bytes = if (s.rawPath != null) {
                    shizukuManager.materializeToCache(s.rawPath)?.readBytes()
                } else {
                    context.contentResolver.openInputStream(Uri.parse(s.uriString))?.use { it.readBytes() }
                } ?: continue
                zip.putNextEntry(ZipEntry(s.name))
                zip.write(bytes)
                zip.closeEntry()
                added++
            }
        }
        if (added == 0) return null
        return saveBytesToDownloads(
            context,
            "${safePack}_${added}fig.zip",
            "application/zip",
            baos.toByteArray()
        )
    }
}
