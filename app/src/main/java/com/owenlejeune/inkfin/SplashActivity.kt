package com.owenlejeune.inkfin

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.owenlejeune.inkfin.core.data.di.AppContainer
import com.owenlejeune.inkfin.core.data.viewmodel.SplashDestination
import com.owenlejeune.inkfin.core.data.viewmodel.SplashViewModel
import com.owenlejeune.inkfin.ui.theme.InkFinTheme

@SuppressLint("CustomSplashScreen")
class SplashActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = AppContainer(applicationContext)

        setContent {
            InkFinTheme {
                val splashViewModel: SplashViewModel = viewModel {
                    SplashViewModel(appContainer.validateSessionUseCase)
                }
                val destination by splashViewModel.destination.collectAsState()

                LaunchedEffect(destination) {
                    when (destination) {
                        SplashDestination.MAIN -> {
                            startActivity(Intent(this@SplashActivity, MainActivity::class.java))
                            finish()
                        }
                        SplashDestination.ONBOARDING -> {
                            startActivity(Intent(this@SplashActivity, OnboardingActivity::class.java))
                            finish()
                        }
                        SplashDestination.LOADING -> { /* Stay on splash screen */ }
                    }
                }

                SplashScreenContent()
            }
        }
    }
}

@Composable
fun SplashScreenContent() {
    Scaffold { innerPadding ->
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
