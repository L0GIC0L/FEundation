package com.feundation.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.feundation.app.ui.AppViewModel
import com.feundation.app.ui.FeApp as FeAppUi
import com.feundation.app.ui.motion.AnimationSpeed

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !vm.ready.value }
        if (savedInstanceState == null) follow(intent)
        enableEdgeToEdge()
        AnimationSpeed.refresh(this)
        // The same recomposer setContent would make, except that animations run at the app's own speed.
        val recomposer = window.decorView.createLifecycleAwareWindowRecomposer(AnimationSpeed, lifecycle)
        setContent(parent = recomposer) { FeAppUi(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        follow(intent)
    }

    /** Does what the widget was tapped for, but not again when the app is opened from the recent apps. */
    private fun follow(intent: Intent) {
        if (intent.action == QUICK_QUIZ && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) vm.askQuickQuiz()
    }

    override fun onStop() {
        super.onStop()
        vm.keepQuiz()
    }

    override fun onStart() {
        super.onStart()
        AnimationSpeed.refresh(this)
    }

    companion object {
        const val QUICK_QUIZ = "com.feundation.app.QUICK_QUIZ"
    }
}
