package com.jaow.stickermanager.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.jaow.stickermanager.BuildConfig
import com.jaow.stickermanager.data.StandaloneSticker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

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
    }

    private val _status = MutableStateFlow(ShizukuStatus.UNAVAILABLE)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val _activeFolder = MutableStateFlow<String?>(null)
    val activeFolder: StateFlow<String?> = _activeFolder.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var fileService: IFileService? = null
    private var isBound = false
    private val cacheDir = File(context.cacheDir, "shizuku_stickers").apply { mkdirs() }

    private val serviceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, FileService::class.java.name))
            .daemon(false)
            .processNameSuffix("file_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            fileService = IFileService.Stub.asInterface(service)
            isBound = true
            _lastError.value = null
            _status.value = ShizukuStatus.READY
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            fileService = null
            isBound = false
            refreshState()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        fileService = null
        isBound = false
        _status.value = ShizukuStatus.UNAVAILABLE
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_PERMISSION) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    bindService()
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
        if (isBound) {
            runCatching { Shizuku.unbindUserService(serviceArgs, serviceConnection, true) }
            isBound = false
            fileService = null
        }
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
        if (fileService != null && isBound) {
            _status.value = ShizukuStatus.READY
        } else {
            bindService()
        }
    }

    fun requestPermission() {
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) {
            _status.value = ShizukuStatus.UNAVAILABLE
            return
        }
        runCatching {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindService()
            } else {
                Shizuku.requestPermission(REQUEST_CODE_PERMISSION)
            }
        }.onFailure { err ->
            _lastError.value = err.message
            _status.value = ShizukuStatus.ERROR
        }
    }

    private fun bindService() {
        if (isBound && fileService != null) {
            _status.value = ShizukuStatus.READY
            return
        }
        _status.value = ShizukuStatus.CONNECTING
        runCatching {
            Shizuku.bindUserService(serviceArgs, serviceConnection)
        }.onFailure { err ->
            _lastError.value = err.message
            _status.value = ShizukuStatus.ERROR
        }
    }

    fun listWhatsAppStickers(): List<StandaloneSticker> {
        val svc = fileService ?: return emptyList()
        val found = mutableListOf<StandaloneSticker>()
        val existingDirs = mutableListOf<String>()

        for (dirPath in WHATSAPP_STICKER_DIRS) {
            val exists = runCatching { svc.exists(dirPath) }.getOrDefault(false)
            if (!exists) continue
            existingDirs.add(dirPath)
            val rows = runCatching { svc.listWebp(dirPath) }.getOrDefault(emptyList())
            for (row in rows) {
                val parts = row.split("|", limit = 4)
                if (parts.size != 4) continue
                val name = parts[0]
                val size = parts[1].toLongOrNull() ?: 0L
                val modified = parts[2].toLongOrNull() ?: 0L
                val fullPath = parts[3]
                found.add(
                    StandaloneSticker(
                        uriString = "shizuku://$fullPath",
                        name = name,
                        sizeBytes = size,
                        lastModified = modified,
                        rawPath = fullPath
                    )
                )
            }
        }
        _activeFolder.value = existingDirs.firstOrNull()
        return found.sortedByDescending { it.lastModified }
    }

    fun materializeToCache(fullPath: String): File? {
        val svc = fileService ?: return null
        val safeName = fullPath.hashCode().toUInt().toString(16) + "_" + fullPath.substringAfterLast('/')
        val outFile = File(cacheDir, safeName)
        if (outFile.exists() && outFile.length() > 0L) return outFile

        return runCatching {
            val pfd = svc.openRead(fullPath) ?: return@runCatching null
            pfd.use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            if (outFile.exists() && outFile.length() > 0L) outFile else null
        }.getOrNull()
    }

    fun deleteFile(fullPath: String): Boolean {
        val svc = fileService ?: return false
        val ok = runCatching { svc.deleteFile(fullPath) }.getOrDefault(false)
        if (ok) {
            val safeName = fullPath.hashCode().toUInt().toString(16) + "_" + fullPath.substringAfterLast('/')
            File(cacheDir, safeName).delete()
        }
        return ok
    }
}
