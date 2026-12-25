package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CartDataStore
import com.example.data.JoembeRepository
import com.example.ui.JoembeApp
import com.example.ui.theme.JoembeTheme
import com.example.viewmodel.JoembeViewModel

class MainActivity : ComponentActivity() {
    private var appViewModel: JoembeViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val factory = viewModelFactory {
            initializer {
                val repo = JoembeRepository(applicationContext)
                val cartStore = CartDataStore(applicationContext)
                JoembeViewModel(repo, cartStore)
            }
        }
        val viewModel = ViewModelProvider(this, factory)[JoembeViewModel::class.java]
        appViewModel = viewModel
        handleStoreDeepLink(intent, viewModel)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            JoembeTheme(themePreset = state.displaySettings.themePreset) {
                JoembeApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        appViewModel?.let { handleStoreDeepLink(intent, it) }
    }

    private fun handleStoreDeepLink(intent: Intent?, viewModel: JoembeViewModel) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val data = intent.data ?: return
        val identifier = when {
            data.scheme.equals("joembe", ignoreCase = true) &&
                data.host.equals("toko", ignoreCase = true) -> {
                data.pathSegments.firstOrNull() ?: data.getQueryParameter("id")
            }
            data.scheme.equals("https", ignoreCase = true) && (
                data.host.equals("usencan23-lang.github.io", ignoreCase = true) ||
                    data.host.equals("gen-lang-client-0907902769.web.app", ignoreCase = true)
                ) -> {
                val segments = data.pathSegments
                val tokoIdx = segments.indexOf("toko")
                if (tokoIdx >= 0 && tokoIdx + 1 < segments.size) {
                    segments[tokoIdx + 1]
                } else {
                    data.getQueryParameter("id") ?: data.getQueryParameter("store")
                }
            }
            else -> null
        }
        if (!identifier.isNullOrBlank()) {
            viewModel.openStorefrontBySlugOrId(identifier)
        }
    }
}
