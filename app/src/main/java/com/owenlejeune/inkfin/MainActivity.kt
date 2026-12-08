package com.owenlejeune.inkfin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.owenlejeune.inkfin.ui.navigation.InkFinNavHost
import com.owenlejeune.inkfin.ui.theme.InkFinTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InkFinTheme {
                InkFinNavHost()
            }
        }
    }
}
