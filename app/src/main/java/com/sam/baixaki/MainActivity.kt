package com.sam.baixaki

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.sam.baixaki.ui.MainScreen
import com.sam.baixaki.ui.MainViewModel
import com.sam.baixaki.ui.MainViewModelFactory
import com.sam.baixaki.ui.theme.BaixakiTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {

    private val sharedTextState = MutableStateFlow<String?>(null)
    private var mainViewModel: MainViewModel? = null

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestRuntimePermissionsIfNeeded()
        handleIncomingShareIntent(intent)

        addOnNewIntentListener { newIntent ->
            setIntent(newIntent)
            handleIncomingShareIntent(newIntent)
        }

        val app = application as BaixakiApplication
        val viewModelFactory = MainViewModelFactory(
            sharedTextFlow = sharedTextState.asStateFlow(),
            onConsumeSharedText = { sharedTextState.value = null },
            context = applicationContext,
            container = app.container
        )
        val viewModel = ViewModelProvider(this, viewModelFactory)[MainViewModel::class.java]
        mainViewModel = viewModel

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            BaixakiTheme(darkTheme = uiState.isDarkTheme) {
                MainScreen(viewModel = viewModel)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            // No Android 10+, o Clipboard só fica legível após a janela ganhar foco!
            mainViewModel?.onAppWindowFocused()
        }
    }

    private fun handleIncomingShareIntent(incoming: Intent?) {
        if (incoming?.action == Intent.ACTION_SEND && incoming.type == "text/plain") {
            val sharedText = incoming.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                sharedTextState.value = sharedText
                incoming.removeExtra(Intent.EXTRA_TEXT)
            }
        }
    }

    private fun requestRuntimePermissionsIfNeeded() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                needed.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isNotEmpty()) {
            permissionsLauncher.launch(needed.toTypedArray())
        }
    }
}
