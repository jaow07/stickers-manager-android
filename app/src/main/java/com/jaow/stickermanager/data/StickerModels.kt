package com.jaow.stickermanager.data

data class StickerItem(
    val fileName: String,
    val emojis: List<String> = listOf("😄")
)

data class StickerPack(
    val identifier: String,
    val name: String,
    val publisher: String,
    val trayImageFile: String = "tray.png",
    val imageDataVersion: Int = 1,
    val stickers: List<StickerItem> = emptyList()
)

data class StandaloneSticker(
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val rawPath: String? = null,
    val packId: String? = null,
    val packName: String? = null,
    val publisher: String? = null,
    val emojis: List<String> = emptyList(),
    val savedInAccount: Boolean = false
)

data class WaPackGroup(
    val key: String,
    val name: String,
    val publisher: String,
    val stickers: List<StandaloneSticker>,
    val isStandalone: Boolean = false
)
