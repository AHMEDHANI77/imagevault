package com.pocketdev.private_vault.ui

import android.content.Context
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.Options
import com.pocketdev.private_vault.data.VaultItemEntity
import com.pocketdev.private_vault.data.VaultRepository
import okio.Buffer

data class VaultPhotoRequest(
    val item: VaultItemEntity,
    val isThumbnail: Boolean
)

class VaultPhotoKeyer : Keyer<VaultPhotoRequest> {
    override fun key(data: VaultPhotoRequest, options: Options): String {
        val kind = if (data.isThumbnail) "thumb" else "full"
        return "vault_${data.item.id}_$kind"
    }
}

class VaultPhotoFetcher(
    private val context: Context,
    private val repository: VaultRepository,
    private val data: VaultPhotoRequest
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bytes = if (data.isThumbnail) {
            repository.decryptThumbnail(data.item)
        } else {
            repository.decryptPhoto(data.item)
        }
        val buffer = Buffer().write(bytes)
        return SourceResult(
            source = ImageSource(buffer, context),
            mimeType = if (data.isThumbnail) "image/jpeg" else data.item.mimeType,
            dataSource = DataSource.MEMORY
        )
    }

    class Factory(
        private val context: Context,
        private val repository: VaultRepository
    ) : Fetcher.Factory<VaultPhotoRequest> {
        override fun create(
            data: VaultPhotoRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = VaultPhotoFetcher(context, repository, data)
    }
}

fun createVaultImageLoader(
    context: Context,
    repository: VaultRepository
): ImageLoader {
    return ImageLoader.Builder(context)
        .diskCache(null)
        .diskCachePolicy(CachePolicy.DISABLED)
        .memoryCache {
            MemoryCache.Builder(context)
                .maxSizePercent(0.20)
                .build()
        }
        .components {
            add(VaultPhotoKeyer())
            add(VaultPhotoFetcher.Factory(context, repository))
        }
        .build()
}
