package com.jaow.stickermanager.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.jaow.stickermanager.BuildConfig
import com.jaow.stickermanager.data.StickerPack
import com.jaow.stickermanager.data.StickerRepository

class StickerContentProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = BuildConfig.CONTENT_PROVIDER_AUTHORITY
        private const val METADATA_CODE = 1
        private const val METADATA_ITEM_CODE = 2
        private const val STICKERS_CODE = 3
        private const val STICKERS_ASSET_CODE = 4

        const val STICKER_PACK_IDENTIFIER_IN_QUERY = "sticker_pack_identifier"
        const val STICKER_PACK_NAME_IN_QUERY = "sticker_pack_name"
        const val STICKER_PACK_PUBLISHER_IN_QUERY = "sticker_pack_publisher"
        const val STICKER_PACK_ICON_IN_QUERY = "sticker_pack_icon"
        const val ANDROID_APP_DOWNLOAD_LINK_IN_QUERY = "android_play_store_link"
        const val IOS_APP_DOWNLOAD_LINK_IN_QUERY = "ios_app_download_link"
        const val PUBLISHER_EMAIL = "sticker_pack_publisher_email"
        const val PUBLISHER_WEBSITE = "sticker_pack_publisher_website"
        const val PRIVACY_POLICY_WEBSITE = "sticker_pack_privacy_policy_website"
        const val LICENSE_AGREEMENT_WEBSITE = "sticker_pack_license_agreement_website"
        const val IMAGE_DATA_VERSION = "image_data_version"
        const val AVOID_CACHE = "whatsapp_will_not_cache_stickers"
        const val ANIMATED_STICKER_PACK = "animated_sticker_pack"

        const val STICKER_FILE_NAME_IN_QUERY = "sticker_file_name"
        const val STICKER_FILE_EMOJI_IN_QUERY = "sticker_emoji"
    }

    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(AUTHORITY, "metadata", METADATA_CODE)
        addURI(AUTHORITY, "metadata/*", METADATA_ITEM_CODE)
        addURI(AUTHORITY, "stickers/*", STICKERS_CODE)
        addURI(AUTHORITY, "stickers_asset/*/*", STICKERS_ASSET_CODE)
    }

    private lateinit var repo: StickerRepository

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        repo = StickerRepository(ctx)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        return when (matcher.match(uri)) {
            METADATA_CODE -> getPackCursor(repo.getPacks(), uri)
            METADATA_ITEM_CODE -> {
                val id = uri.lastPathSegment ?: return null
                val pack = repo.getPack(id) ?: return null
                getPackCursor(listOf(pack), uri)
            }
            STICKERS_CODE -> {
                val id = uri.lastPathSegment ?: return null
                val pack = repo.getPack(id) ?: return null
                val cursor = MatrixCursor(arrayOf(STICKER_FILE_NAME_IN_QUERY, STICKER_FILE_EMOJI_IN_QUERY))
                for (sticker in pack.stickers) {
                    cursor.addRow(arrayOf(sticker.fileName, sticker.emojis.joinToString(",")))
                }
                context?.let { cursor.setNotificationUri(it.contentResolver, uri) }
                cursor
            }
            else -> null
        }
    }

    private fun getPackCursor(packs: List<StickerPack>, uri: Uri): Cursor {
        val cursor = MatrixCursor(
            arrayOf(
                STICKER_PACK_IDENTIFIER_IN_QUERY,
                STICKER_PACK_NAME_IN_QUERY,
                STICKER_PACK_PUBLISHER_IN_QUERY,
                STICKER_PACK_ICON_IN_QUERY,
                ANDROID_APP_DOWNLOAD_LINK_IN_QUERY,
                IOS_APP_DOWNLOAD_LINK_IN_QUERY,
                PUBLISHER_EMAIL,
                PUBLISHER_WEBSITE,
                PRIVACY_POLICY_WEBSITE,
                LICENSE_AGREEMENT_WEBSITE,
                IMAGE_DATA_VERSION,
                AVOID_CACHE,
                ANIMATED_STICKER_PACK
            )
        )
        for (p in packs) {
            cursor.addRow(
                arrayOf<Any>(
                    p.identifier,
                    p.name,
                    p.publisher,
                    p.trayImageFile,
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    p.imageDataVersion.toString(),
                    0,
                    0
                )
            )
        }
        context?.let { cursor.setNotificationUri(it.contentResolver, uri) }
        return cursor
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (matcher.match(uri) != STICKERS_ASSET_CODE) return null
        val segments = uri.pathSegments
        if (segments.size < 3) return null
        val identifier = segments[1]
        val fileName = segments[2]
        val file = repo.getAssetFile(identifier, fileName) ?: return null
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }

    override fun getType(uri: Uri): String? {
        return when (matcher.match(uri)) {
            METADATA_CODE -> "vnd.android.cursor.dir/vnd.$AUTHORITY.metadata"
            METADATA_ITEM_CODE -> "vnd.android.cursor.item/vnd.$AUTHORITY.metadata"
            STICKERS_CODE -> "vnd.android.cursor.dir/vnd.$AUTHORITY.stickers"
            STICKERS_ASSET_CODE -> {
                if (uri.lastPathSegment?.endsWith(".png", true) == true) "image/png" else "image/webp"
            }
            else -> null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
