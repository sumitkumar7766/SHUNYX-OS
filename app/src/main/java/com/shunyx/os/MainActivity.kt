package com.shunyx.os

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.shunyx.os.core.theme.ShunyxOSTheme
import com.shunyx.os.navigation.ShunyxRootApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkScrim = 0xFF050705.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(darkScrim),
            navigationBarStyle = SystemBarStyle.dark(darkScrim)
        )

        val container = (application as ShunyxApplication).container
        setContent {
            ShunyxOSTheme {
                ShunyxRootApp(container = container)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val container = (application as ShunyxApplication).container
        container.pinAuthenticationManager.clearSession()
    }
}
