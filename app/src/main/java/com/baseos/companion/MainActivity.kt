package com.baseos.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.baseos.companion.ui.navigation.BaseOsNavHost
import com.baseos.companion.ui.theme.BaseOsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as BaseOsApp).repository
        setContent {
            BaseOsTheme {
                BaseOsNavHost(repository = repository)
            }
        }
    }
}
