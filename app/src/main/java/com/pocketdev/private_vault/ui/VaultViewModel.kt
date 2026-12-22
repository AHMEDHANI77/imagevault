package com.pocketdev.private_vault.ui

import android.app.Application
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pocketdev.private_vault.data.VaultDatabase
import com.pocketdev.private_vault.data.VaultItemEntity
import com.pocketdev.private_vault.data.VaultRepository
import com.pocketdev.private_vault.data.VaultStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = VaultStorage(application)
    private val dao = VaultDatabase.getInstance(application).vaultDao()
    val repository = VaultRepository(application, dao, storage)
    val imageLoader = createVaultImageLoader(application, repository)

    val items: StateFlow<List<VaultItemEntity>> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _pendingImports = MutableStateFlow<List<Uri>>(emptyList())
    val pendingImports: StateFlow<List<Uri>> = _pendingImports.asStateFlow()

    init {
        repository.cleanupSharedTempFiles()
    }

    /** Photos shared into the app are kept here until the vault is unlocked. */
    fun queueIncoming(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _pendingImports.update { (it + uris).distinct() }
    }

    fun importPending() {
        val pending = _pendingImports.value
        if (pending.isEmpty()) return
        _pendingImports.value = emptyList()
        importPhotos(pending)
    }

    fun importPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            try {
                repository.importPhotos(uris)
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun deleteItem(item: VaultItemEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteItem(item)
            onDeleted()
        }
    }

    suspend fun createShareUri(item: VaultItemEntity): Uri {
        val tempFile = repository.createTempShareFile(item)
        val app = getApplication<Application>()
        return FileProvider.getUriForFile(
            app,
            "${app.packageName}.fileprovider",
            tempFile
        )
    }

    override fun onCleared() {
        super.onCleared()
        imageLoader.shutdown()
    }
}
