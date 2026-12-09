package com.owenlejeune.inkfin

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.owenlejeune.inkfin.core.client.JellyfinApiService
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.data.repository.AuthRepositoryImpl
import com.owenlejeune.inkfin.core.data.usecase.AuthenticateUseCase
import com.owenlejeune.inkfin.core.data.viewmodel.LoginViewModel
import com.owenlejeune.inkfin.ui.screens.LoginScreen
import com.owenlejeune.inkfin.ui.theme.InkFinTheme

class OnboardingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val apiService = JellyfinApiService()
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val authRepository = AuthRepositoryImpl(apiService, prefsRepo)
        val authenticateUseCase = AuthenticateUseCase(authRepository)

        setContent {
            InkFinTheme {
                val loginViewModel: LoginViewModel = viewModel {
                    LoginViewModel(authenticateUseCase)
                }
                val uiState by loginViewModel.uiState.collectAsState()

                LaunchedEffect(uiState.isAuthenticated) {
                    if (uiState.isAuthenticated) {
                        startActivity(Intent(this@OnboardingActivity, MainActivity::class.java))
                        finish()
                    }
                }

                LoginScreen(
                    uiState = uiState,
                    onServerUrlChanged = loginViewModel::onServerUrlChanged,
                    onUsernameChanged = loginViewModel::onUsernameChanged,
                    onPasswordChanged = loginViewModel::onPasswordChanged,
                    onLoginClick = loginViewModel::login
                )
            }
        }
    }
}
