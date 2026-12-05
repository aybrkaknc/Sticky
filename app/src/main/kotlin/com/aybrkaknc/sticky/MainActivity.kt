package com.aybrkaknc.sticky

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import com.ramcosta.composedestinations.animations.NavHostAnimatedDestinationStyle
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.navigation.NavController
import com.ramcosta.composedestinations.DestinationsNavHost
import com.ramcosta.composedestinations.annotation.RootGraph
import androidx.navigation.compose.rememberNavController
import com.ramcosta.composedestinations.annotation.Destination
import com.aybrkaknc.sticky.screens.HomeScreen
import com.aybrkaknc.sticky.ui.theme.StickyTheme
import com.aybrkaknc.sticky.util.IncomingImages
import com.aybrkaknc.sticky.util.LanguageManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) =
        super.attachBaseContext(LanguageManager.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (savedInstanceState == null) shareImages(intent)
        setContent { ApplicationContent() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shareImages(intent)
    }

    private fun shareImages(intent: Intent?) {
        lifecycleScope.launch(Dispatchers.IO) { IncomingImages.handle(applicationContext, intent) }
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        Log.d("ActivityResult", "requestCode: $requestCode, resultCode: $resultCode")

        if (requestCode == 200 && resultCode == Activity.RESULT_CANCELED && data != null) {
            val validationError = data.getStringExtra("validation_error")
            Log.e("AddStickerPack", "Validation failed: $validationError")
        }
    }
}

val LocalNavigator = compositionLocalOf<NavController> { error(Unit) }

@Destination<RootGraph>(start = true)
@Composable
fun NavRoot() = HomeScreen()

@Composable
internal fun ApplicationContent() = StickyTheme {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        val navController = rememberNavController()

        CompositionLocalProvider(LocalNavigator provides navController) {
            DestinationsNavHost(
                navGraph = NavGraphs.root,
                navController = navController,
                defaultTransitions = StickyTransitions
            )
        }
    }
}

private const val NAV_MS = 280

/** Screens slide in from the right and fade; going back reverses it, and the screen underneath only drifts. */
private object StickyTransitions : NavHostAnimatedDestinationStyle() {
    override val enterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideInHorizontally(tween(NAV_MS)) { it / 4 } + fadeIn(tween(NAV_MS))
    }
    override val exitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutHorizontally(tween(NAV_MS)) { -it / 8 } + fadeOut(tween(NAV_MS))
    }
    override val popEnterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideInHorizontally(tween(NAV_MS)) { -it / 8 } + fadeIn(tween(NAV_MS))
    }
    override val popExitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutHorizontally(tween(NAV_MS)) { it / 4 } + fadeOut(tween(NAV_MS))
    }
}
