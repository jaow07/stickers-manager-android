package com.jaow.stickermanager.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.jaow.stickermanager.data.StickerPack
import com.jaow.stickermanager.provider.StickerContentProvider

object WhatsAppHelper {

    const val REQUEST_ADD_PACK = 2001
    private const val ACTION_ENABLE_PACK = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
    private const val EXTRA_PACK_ID = "sticker_pack_id"
    private const val EXTRA_PACK_AUTHORITY = "sticker_pack_authority"
    private const val EXTRA_PACK_NAME = "sticker_pack_name"

    fun isWhatsAppInstalled(context: Context, packageName: String = "com.whatsapp"): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun notifyPackChanged(context: Context, identifier: String) {
        val base = Uri.parse("content://${StickerContentProvider.AUTHORITY}")
        context.contentResolver.notifyChange(Uri.withAppendedPath(base, "metadata"), null)
        context.contentResolver.notifyChange(Uri.withAppendedPath(base, "metadata/$identifier"), null)
        context.contentResolver.notifyChange(Uri.withAppendedPath(base, "stickers/$identifier"), null)
    }

    fun buildAddPackIntent(pack: StickerPack, targetPackage: String? = null): Intent {
        return Intent(ACTION_ENABLE_PACK).apply {
            putExtra(EXTRA_PACK_ID, pack.identifier)
            putExtra(EXTRA_PACK_AUTHORITY, StickerContentProvider.AUTHORITY)
            putExtra(EXTRA_PACK_NAME, pack.name)
            if (targetPackage != null) setPackage(targetPackage)
        }
    }

    fun launchAddPack(activity: Activity, pack: StickerPack): Result<String> {
        if (pack.stickers.size < 3) {
            return Result.failure(IllegalStateException("Adicione pelo menos 3 figurinhas ao pack para enviar ao WhatsApp."))
        }
        val pkg = when {
            isWhatsAppInstalled(activity, "com.whatsapp") -> "com.whatsapp"
            isWhatsAppInstalled(activity, "com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> return Result.failure(IllegalStateException("WhatsApp não encontrado neste aparelho."))
        }
        return runCatching {
            val intent = buildAddPackIntent(pack, pkg)
            @Suppress("DEPRECATION")
            activity.startActivityForResult(intent, REQUEST_ADD_PACK)
            if (pkg == "com.whatsapp.w4b") "WhatsApp Business" else "WhatsApp"
        }
    }
}
