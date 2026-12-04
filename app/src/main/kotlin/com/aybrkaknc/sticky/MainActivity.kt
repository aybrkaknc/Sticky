package com.aybrkaknc.sticky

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
                navController = navController
            )
        }
    }
}
