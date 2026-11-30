package com.shunyx.os

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.shunyx.os.core.theme.ShunyxOSTheme
import com.shunyx.os.navigation.ShunyxRootApp
import com.shunyx.os.ui.components.BlockSystemKeyboard

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        val darkScrim = 0xFF050705.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(darkScrim),
            navigationBarStyle = SystemBarStyle.dark(darkScrim)
        )

        val container = (application as ShunyxApplication).container
        setContent {
            ShunyxOSTheme {
                BlockSystemKeyboard {
                    ShunyxRootApp(container = container)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val container = (application as ShunyxApplication).container
        container.securityEngine.onAppBackgrounded()
    }
}
