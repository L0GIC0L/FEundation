package com.feundation.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.FeApp as FeAppUi
import com.feundation.app.ui.theme.FeTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !vm.ready.value }
        enableEdgeToEdge()
        setContent {
            val user by vm.user.collectAsStateWithLifecycle()
            FeTheme(themeMode = user.themeMode, dynamicColor = user.dynamicColor) {
                FeAppUi(vm)
            }
        }
    }
}
