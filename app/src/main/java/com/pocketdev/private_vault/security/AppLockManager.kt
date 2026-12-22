package com.pocketdev.private_vault.security

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppLockManager : DefaultLifecycleObserver {
    private val _isLocked = MutableStateFlow(true)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var initialized = false
    private var skipNextStopLock = false

    fun init() {
        if (initialized) return
        initialized = true
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    /**
     * Call right before launching a system screen from inside the vault
     * (photo picker, share chooser). The vault stays unlocked when the user
     * comes back from that screen instead of asking for biometrics again.
     */
    fun expectExternalLaunch() {
        skipNextStopLock = true
    }

    fun unlock() {
        _isLocked.value = false
    }

    fun lock() {
        _isLocked.value = true
    }

    override fun onStart(owner: LifecycleOwner) {
        // Any pending external launch has finished (or never caused a stop).
        skipNextStopLock = false
    }

    override fun onStop(owner: LifecycleOwner) {
        if (skipNextStopLock) {
            skipNextStopLock = false
            return
        }
        lock()
    }
}
