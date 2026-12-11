package com.pocketdev.private_vault.data

import android.content.Context
import java.io.File

class VaultStorage(context: Context) {
    private val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }
    private val sharedTempDir = File(context.cacheDir, "shared_temp").apply { mkdirs() }

    fun vaultFile(fileName: String): File = File(vaultDir, fileName)

    fun thumbFile(fileName: String): File = File(vaultDir, fileName)

    fun createSharedTempFile(displayName: String): File {
        sharedTempDir.mkdirs()
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(sharedTempDir, "${System.currentTimeMillis()}_$safeName")
    }

    fun cleanupSharedTempFiles() {
        if (sharedTempDir.exists()) {
            sharedTempDir.listFiles()?.forEach { it.delete() }
        }
    }
}
