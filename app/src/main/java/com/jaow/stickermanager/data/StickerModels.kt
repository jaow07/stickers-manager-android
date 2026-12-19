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
    val rawPath: String? = null
)
