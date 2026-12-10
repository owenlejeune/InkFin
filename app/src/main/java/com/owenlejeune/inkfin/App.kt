package com.owenlejeune.inkfin

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.owenlejeune.inkfin.core.data.model.ServerConfig
import com.owenlejeune.inkfin.core.data.repository.AuthRepository
import com.owenlejeune.inkfin.core.data.viewmodel.LoginViewModel
import com.owenlejeune.inkfin.ui.screens.InkFinNavHost
import com.owenlejeune.inkfin.ui.screens.LoginScreen
import com.owenlejeune.inkfin.ui.theme.InkFinTheme
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App(
    adaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfo(supportLargeAndXLargeWidth = true),
    authRepository: AuthRepository = koinInject()
) {
    val serverConfigFlow = remember(authRepository) {
        authRepository.serverConfigFlow.map<ServerConfig, ServerConfig?> { it }
    }
    val serverConfigState by serverConfigFlow.collectAsStateWithLifecycle(initialValue = null)

    InkFinTheme {
        AnimatedContent(
            targetState = serverConfigState,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "AppEntryTransition"
        ) { config ->
            if (config == null) {
                SplashScreenContent()
            } else {
                val isAuthenticated = !config.token.isNullOrEmpty() &&
                    !config.userId.isNullOrEmpty() &&
                    config.serverUrl.isNotBlank()

                if (isAuthenticated) {
                    InkFinNavHost(
                        windowSizeClass = adaptiveInfo.windowSizeClass
                    )
                } else {
                    val loginViewModel: LoginViewModel = koinViewModel()
                    val uiState by loginViewModel.uiState.collectAsStateWithLifecycle()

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
}

@Composable
fun SplashScreenContent(
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLargeEmphasized,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(24.dp))

            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
