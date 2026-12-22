package com.pocketdev.private_vault.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.pocketdev.private_vault.crypto.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

class VaultRepository(
    private val context: Context,
    private val dao: VaultDao,
    private val storage: VaultStorage
) {
    fun observeAll(): Flow<List<VaultItemEntity>> = dao.observeAll()

    suspend fun getById(id: Long): VaultItemEntity? = withContext(Dispatchers.IO) {
        dao.getById(id)
    }

    suspend fun importPhotos(uris: List<Uri>) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        for (uri in uris) {
            try {
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: continue
                val mimeType = resolver.getType(uri) ?: "image/jpeg"
                val displayName = queryDisplayName(uri) ?: "photo_${System.currentTimeMillis()}.jpg"

                val thumbBytes = createThumbnailBytes(rawBytes)
                val id = UUID.randomUUID().toString()
                val vaultFileName = "$id.vault"
                val thumbFileName = "$id.thumb"

                storage.vaultFile(vaultFileName).writeBytes(VaultCrypto.encrypt(rawBytes))
                storage.thumbFile(thumbFileName).writeBytes(VaultCrypto.encrypt(thumbBytes))

                dao.insert(
                    VaultItemEntity(
                        displayName = displayName,
                        mimeType = mimeType,
                        sizeBytes = rawBytes.size.toLong(),
                        createdAt = System.currentTimeMillis(),
                        vaultFileName = vaultFileName,
                        thumbFileName = thumbFileName
                    )
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Skip items the sender did not grant access to or that cannot be read.
            }
        }
    }

    suspend fun decryptThumbnail(item: VaultItemEntity): ByteArray = withContext(Dispatchers.IO) {
        val encrypted = storage.thumbFile(item.thumbFileName).readBytes()
        VaultCrypto.decrypt(encrypted)
    }

    suspend fun decryptPhoto(item: VaultItemEntity): ByteArray = withContext(Dispatchers.IO) {
        val encrypted = storage.vaultFile(item.vaultFileName).readBytes()
        VaultCrypto.decrypt(encrypted)
    }

    suspend fun deleteItem(item: VaultItemEntity) = withContext(Dispatchers.IO) {
        storage.vaultFile(item.vaultFileName).delete()
        storage.thumbFile(item.thumbFileName).delete()
        dao.delete(item)
    }

    suspend fun createTempShareFile(item: VaultItemEntity): File = withContext(Dispatchers.IO) {
        val plaintext = decryptPhoto(item)
        val tempFile = storage.createSharedTempFile(item.displayName)
        tempFile.writeBytes(plaintext)
        tempFile
    }

    fun cleanupSharedTempFiles() {
        storage.cleanupSharedTempFiles()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }

    private fun createThumbnailBytes(imageBytes: ByteArray): ByteArray {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, options)

        val maxDim = 320
        var sampleSize = 1
        while (options.outWidth / sampleSize > maxDim * 2 || options.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, decodeOptions)
            ?: return imageBytes

        val scale = minOf(
            maxDim.toFloat() / bitmap.width.coerceAtLeast(1),
            maxDim.toFloat() / bitmap.height.coerceAtLeast(1),
            1f
        )
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { if (it != bitmap) bitmap.recycle() }
        } else {
            bitmap
        }

        return ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            scaled.recycle()
            out.toByteArray()
        }
    }
}
