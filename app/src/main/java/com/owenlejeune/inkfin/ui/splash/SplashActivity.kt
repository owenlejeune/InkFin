package com.owenlejeune.inkfin.ui.splash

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.owenlejeune.inkfin.MainActivity
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.network.JellyfinApiService
import com.owenlejeune.inkfin.core.network.JellyfinConfig
import com.owenlejeune.inkfin.ui.auth.OnboardingActivity
import com.owenlejeune.inkfin.ui.theme.InkFinTheme
import kotlinx.coroutines.flow.first

@SuppressLint("CustomSplashScreen")
class SplashActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val apiService = JellyfinApiService()
        val prefsRepo = UserPreferencesRepository(applicationContext)

        setContent {
            InkFinTheme {
                LaunchedEffect(Unit) {
                    val serverConfig = prefsRepo.serverConfigFlow.first()
                    val token = serverConfig.token
                    val userId = serverConfig.userId
                    val serverUrl = serverConfig.serverUrl

                    if (!token.isNullOrEmpty() && !userId.isNullOrEmpty() && serverUrl.isNotBlank()) {
                        val config = JellyfinConfig(
                            serverUrl = serverUrl,
                            accessToken = token,
                            userId = userId
                        )

                        val isValid = runCatching {
                            apiService.getUserLibraries(config)
                        }.isSuccess

                        if (isValid) {
                            startActivity(Intent(this@SplashActivity, MainActivity::class.java))
                        } else {
                            startActivity(Intent(this@SplashActivity, OnboardingActivity::class.java))
                        }
                    } else {
                        startActivity(Intent(this@SplashActivity, OnboardingActivity::class.java))
                    }
                    finish()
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
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(24.dp))

            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
