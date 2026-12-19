package com.jaow.stickermanager.shizuku

import android.os.ParcelFileDescriptor
import java.io.File
import kotlin.system.exitProcess

class FileService : IFileService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exists(path: String): Boolean {
        return try {
            File(path).exists()
        } catch (_: Throwable) {
            false
        }
    }

    override fun listWebp(dirPath: String): List<String> {
        return try {
            val dir = File(dirPath)
            if (!dir.exists() || !dir.isDirectory) return emptyList()
            val files = dir.listFiles() ?: return emptyList()
            files.asSequence()
                .filter { it.isFile && it.name.endsWith(".webp", ignoreCase = true) }
                .sortedByDescending { it.lastModified() }
                .map { "${it.name}|${it.length()}|${it.lastModified()}|${it.absolutePath}" }
                .toList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    override fun openRead(path: String): ParcelFileDescriptor? {
        return try {
            val f = File(path)
            if (!f.exists() || !f.isFile) return null
            ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
        } catch (_: Throwable) {
            null
        }
    }

    override fun deleteFile(path: String): Boolean {
        return try {
            val f = File(path)
            f.exists() && f.isFile && f.delete()
        } catch (_: Throwable) {
            false
        }
    }
}
