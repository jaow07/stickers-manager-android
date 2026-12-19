package com.jaow.stickermanager.shizuku

import android.content.Context
import android.content.pm.PackageManager
import android.util.Base64
import com.jaow.stickermanager.data.StandaloneSticker
import com.jaow.stickermanager.util.StickerExifMetadata
import com.jaow.stickermanager.util.WebpMetadataParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.lang.reflect.Method
import java.util.concurrent.Semaphore

enum class ShizukuStatus {
    UNAVAILABLE,
    NEEDS_PERMISSION,
    CONNECTING,
    READY,
    ERROR
}

data class ShizukuStickerRef(val path: String)

class ShizukuManager(private val context: Context) {

    companion object {
        const val REQUEST_CODE_PERMISSION = 10042

        val WHATSAPP_STICKER_DIRS = listOf(
            "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers",
            "/storage/emulated/0/WhatsApp/Media/WhatsApp Stickers",
            "/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Stickers",
            "/storage/emulated/0/WhatsApp Business/Media/WhatsApp Business Stickers"
        )

        val WHATSAPP_BACKUP_STICKER_DIRS = listOf(
            "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Backups/Stickers",
            "/storage/emulated/0/WhatsApp/Backups/Stickers",
            "/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp Business/Backups/Stickers",
            "/storage/emulated/0/WhatsApp Business/Backups/Stickers"
        )
    }

    private val _status = MutableStateFlow(ShizukuStatus.UNAVAILABLE)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val _activeFolder = MutableStateFlow<String?>(null)
    val activeFolder: StateFlow<String?> = _activeFolder.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val cacheDir = File(context.cacheDir, "shizuku_stickers").apply { mkdirs() }
    private val fetchLimiter = Semaphore(6)

    private val newProcessMethod: Method? by lazy {
        runCatching {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
        }.getOrNull()
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        _status.value = ShizukuStatus.UNAVAILABLE
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_PERMISSION) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    _lastError.value = null
                    _status.value = ShizukuStatus.READY
                } else {
                    _status.value = ShizukuStatus.NEEDS_PERMISSION
                }
            }
        }

    fun register() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshState()
    }

    fun unregister() {
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
    }

    fun refreshState() {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) {
            _status.value = ShizukuStatus.UNAVAILABLE
            return
        }
        val granted = runCatching {
            if (Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            _status.value = ShizukuStatus.NEEDS_PERMISSION
            return
        }
        if (newProcessMethod == null) {
            _lastError.value = "Shizuku.newProcess indisponível nesta versão."
            _status.value = ShizukuStatus.ERROR
            return
        }
        _lastError.value = null
        _status.value = ShizukuStatus.READY
    }

    fun requestPermission() {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) {
            _status.value = ShizukuStatus.UNAVAILABLE
            return
        }
        runCatching {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                _status.value = ShizukuStatus.READY
            } else {
                Shizuku.requestPermission(REQUEST_CODE_PERMISSION)
            }
        }.onFailure { err ->
            _lastError.value = err.message
            _status.value = ShizukuStatus.ERROR
        }
    }

    private fun shellQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    private fun execSh(command: String): Process? {
        val method = newProcessMethod ?: return null
        return runCatching {
            method.invoke(null, arrayOf("sh", "-c", command), null, null) as? Process
        }.getOrNull()
    }

    private fun execShBytes(command: String): Pair<Int, ByteArray>? {
        val proc = execSh(command) ?: return null
        return try {
            val out = ByteArrayOutputStream()
            proc.inputStream.use { input -> input.copyTo(out) }
            val code = proc.waitFor()
            code to out.toByteArray()
        } catch (_: Throwable) {
            runCatching { proc.destroy() }
            null
        }
    }

    private fun hexToWaBase64(hex: String): String? {
        if (hex.length != 64) return null
        return runCatching {
            val bytes = ByteArray(32) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            Base64.encodeToString(bytes, Base64.NO_WRAP).replace('/', '-')
        }.getOrNull()
    }

    private fun loadBackupStickerHashes(): Set<String> {
        val hashes = HashSet<String>()
        for (bkDir in WHATSAPP_BACKUP_STICKER_DIRS) {
            val qDir = shellQuote(bkDir)
            val res = execShBytes("[ -d $qDir ] && ls -1 $qDir 2>/dev/null || true") ?: continue
            val text = res.second.toString(Charsets.UTF_8)
            for (line in text.lineSequence()) {
                val name = line.trim()
                when {
                    name.endsWith(".webp.crypt15") ->
                        hashes.add(name.removeSuffix(".webp.crypt15"))
                    name.endsWith(".was.crypt15") ->
                        hashes.add(name.removeSuffix(".was.crypt15"))
                    name.endsWith(".webp.crypt14") ->
                        hashes.add(name.removeSuffix(".webp.crypt14"))
                }
            }
        }
        return hashes
    }

    private fun computeDirHashes(dirPath: String): Map<String, String> {
        val qDir = shellQuote(dirPath)
        val cmd = "[ -d $qDir ] && cd $qDir && sha256sum *.webp *.WEBP 2>/dev/null || true"
        val res = execShBytes(cmd) ?: return emptyMap()
        val map = HashMap<String, String>()
        val text = res.second.toString(Charsets.UTF_8)
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.length < 66) continue
            val spaceIdx = trimmed.indexOf(' ')
            if (spaceIdx != 64) continue
            val hex = trimmed.substring(0, 64)
            val fileName = trimmed.substring(spaceIdx).trim()
            val waHash = hexToWaBase64(hex) ?: continue
            map[fileName] = waHash
        }
        return map
    }

    fun listWhatsAppStickers(): List<StandaloneSticker> {
        val found = mutableListOf<StandaloneSticker>()
        val existingDirs = mutableListOf<String>()
        val backupHashes = loadBackupStickerHashes()

        for (dirPath in WHATSAPP_STICKER_DIRS) {
            val qDir = shellQuote(dirPath)
            val cmd = "[ -d $qDir ] && stat -c '%s|%Y|%n' $qDir/*.webp $qDir/*.WEBP 2>/dev/null || true"
            val result = execShBytes(cmd) ?: continue
            val text = result.second.toString(Charsets.UTF_8).trim()
            if (text.isEmpty()) continue
            existingDirs.add(dirPath)
            val dirHashes = if (backupHashes.isNotEmpty()) computeDirHashes(dirPath) else emptyMap()
            for (line in text.lineSequence()) {
                val parts = line.split("|", limit = 3)
                if (parts.size != 3) continue
                val size = parts[0].toLongOrNull() ?: 0L
                val modifiedSec = parts[1].toLongOrNull() ?: 0L
                val fullPath = parts[2].trim()
                if (fullPath.isEmpty() || !fullPath.endsWith(".webp", ignoreCase = true)) continue
                val name = fullPath.substringAfterLast('/')
                val waHash = dirHashes[name]
                val saved = waHash != null && backupHashes.contains(waHash)
                found.add(
                    StandaloneSticker(
                        uriString = "shizuku://$fullPath",
                        name = name,
                        sizeBytes = size,
                        lastModified = modifiedSec * 1000L,
                        rawPath = fullPath,
                        savedInAccount = saved
                    )
                )
            }
        }
        _activeFolder.value = existingDirs.firstOrNull()
        return found.sortedByDescending { it.lastModified }
    }

    fun materializeToCache(fullPath: String): File? {
        val safeName = fullPath.hashCode().toUInt().toString(16) + "_" + fullPath.substringAfterLast('/')
        val outFile = File(cacheDir, safeName)
        if (outFile.exists() && outFile.length() > 0L) return outFile

        fetchLimiter.acquire()
        return try {
            if (outFile.exists() && outFile.length() > 0L) return outFile
            val tmpFile = File(cacheDir, "$safeName.tmp")
            val proc = execSh("cat ${shellQuote(fullPath)}") ?: return null
            var bytesWritten = 0L
            proc.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    bytesWritten = input.copyTo(output)
                }
            }
            val code = proc.waitFor()
            if (code == 0 && bytesWritten > 0L) {
                tmpFile.renameTo(outFile)
                outFile
            } else {
                tmpFile.delete()
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            fetchLimiter.release()
        }
    }

    fun readMetadata(fullPath: String, sizeBytes: Long): StickerExifMetadata? {
        // Fast path: if already cached as a file in cacheDir, parse directly with zero shell call
        val safeName = fullPath.hashCode().toUInt().toString(16) + "_" + fullPath.substringAfterLast('/')
        val cachedFile = File(cacheDir, safeName)
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            return runCatching { WebpMetadataParser.parse(cachedFile.readBytes()) }.getOrNull()
        }

        // Fast Shizuku path: EXIF JSON chunk is normally at the tail of WebP
        val qPath = shellQuote(fullPath)
        val tailCmd = if (sizeBytes in 1..6144) "cat $qPath" else "tail -c 6144 $qPath"
        val tailRes = execShBytes(tailCmd)
        if (tailRes != null && tailRes.first == 0) {
            WebpMetadataParser.parse(tailRes.second)?.let { return it }
        }
        return null
    }

    fun deleteFile(fullPath: String): Boolean {
        val result = execShBytes("rm -f ${shellQuote(fullPath)}") ?: return false
        val ok = result.first == 0
        if (ok) {
            val safeName = fullPath.hashCode().toUInt().toString(16) + "_" + fullPath.substringAfterLast('/')
            File(cacheDir, safeName).delete()
        }
        return ok
    }
}
