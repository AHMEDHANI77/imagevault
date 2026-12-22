package com.pocketdev.private_vault

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pocketdev.private_vault.security.AppLockManager
import com.pocketdev.private_vault.security.BiometricHelper
import com.pocketdev.private_vault.ui.LockScreen
import com.pocketdev.private_vault.ui.PhotoDetailScreen
import com.pocketdev.private_vault.ui.VaultGridScreen
import com.pocketdev.private_vault.ui.VaultViewModel
import com.pocketdev.private_vault.ui.theme.PrivateVaultTheme

class MainActivity : FragmentActivity() {
    private val vaultViewModel: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        AppLockManager.init()
        vaultViewModel.queueIncoming(extractSharedUris(intent))

        setContent {
            PrivateVaultTheme {
                val isLocked by AppLockManager.isLocked.collectAsStateWithLifecycle()
                val pendingImports by vaultViewModel.pendingImports.collectAsStateWithLifecycle()
                var authError by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(isLocked, pendingImports) {
                    if (!isLocked && pendingImports.isNotEmpty()) {
                        vaultViewModel.importPending()
                    }
                }

                if (isLocked) {
                    LockScreen(
                        errorMessage = authError,
                        onUnlockClick = {
                            authError = null
                            BiometricHelper.authenticate(
                                activity = this,
                                title = "Unlock Private Vault",
                                subtitle = "Use biometrics or device PIN",
                                onSuccess = { AppLockManager.unlock() },
                                onError = { err -> authError = err }
                            )
                        }
                    )
                } else {
                    val navController = rememberNavController()
                    val items by vaultViewModel.items.collectAsStateWithLifecycle()

                    NavHost(
                        navController = navController,
                        startDestination = "grid"
                    ) {
                        composable("grid") {
                            VaultGridScreen(
                                viewModel = vaultViewModel,
                                onItemClick = { item ->
                                    navController.navigate("detail/${item.id}")
                                },
                                onLockClick = {
                                    AppLockManager.lock()
                                }
                            )
                        }
                        composable(
                            route = "detail/{itemId}",
                            arguments = listOf(navArgument("itemId") { type = NavType.LongType })
                        ) { backStackEntry ->
                            val itemId = backStackEntry.arguments?.getLong("itemId")
                            val item = items.firstOrNull { it.id == itemId }
                            if (item != null) {
                                PhotoDetailScreen(
                                    item = item,
                                    viewModel = vaultViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        vaultViewModel.queueIncoming(extractSharedUris(intent))
    }

    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val uris = mutableListOf<Uri>()

        fun add(uri: Uri?) {
            if (uri != null) uris.add(uri)
        }

        when (intent.action) {
            Intent.ACTION_SEND -> add(extractStreamExtra(intent))
            Intent.ACTION_SEND_MULTIPLE -> {
                val streams: List<Uri>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                streams?.let { uris.addAll(it) }
            }
        }

        intent.clipData?.let { clip ->
            for (index in 0 until clip.itemCount) {
                add(clip.getItemAt(index).uri)
            }
        }

        return uris.distinct()
    }

    private fun extractStreamExtra(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}
