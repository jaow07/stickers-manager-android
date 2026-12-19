package com.jaow.stickermanager.shizuku

import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import okio.buffer
import okio.source

class ShizukuStickerFetcher(
    private val manager: ShizukuManager,
    private val ref: ShizukuStickerRef,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val file = manager.materializeToCache(ref.path) ?: return null
        return SourceResult(
            source = ImageSource(file.source().buffer(), options.context),
            mimeType = "image/webp",
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val manager: ShizukuManager) : Fetcher.Factory<ShizukuStickerRef> {
        override fun create(
            data: ShizukuStickerRef,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = ShizukuStickerFetcher(manager, data, options)
    }
}
