package com.kuralpay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kuralpay.ui.navigation.KuralPayRoot
import com.kuralpay.ui.theme.KuralPayTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single activity hosting the whole Compose UI.
 *
 * The splash screen stays visible until [MainViewModel] knows whether onboarding
 * has been completed, so the user never sees a flash of the wrong start screen.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.uiState.value is MainUiState.Loading }
        enableEdgeToEdge()

        setContent {
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            KuralPayTheme {
                if (state is MainUiState.Ready) {
                    KuralPayRoot(
                        onboardingCompleted = state.onboardingCompleted,
                        onOnboardingFinished = viewModel::completeOnboarding,
                    )
                }
            }
        }
    }
}
