package com.pocketdev.private_vault

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        AppLockManager.init()

        setContent {
            MaterialTheme {
                val isLocked by AppLockManager.isLocked.collectAsStateWithLifecycle()
                var authError by remember { mutableStateOf<String?>(null) }
                val vaultViewModel: VaultViewModel = viewModel()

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
}
