package com.ayach.rafiq

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ayach.rafiq.ui.EvalScreen
import com.ayach.rafiq.ui.HomeScreen
import com.ayach.rafiq.ui.RafiqTheme
import com.ayach.rafiq.ui.SettingsScreen

private enum class Screen { Home, Settings, Eval }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RafiqTheme {
                val vm: RafiqViewModel = viewModel()
                var screen by rememberSaveable { mutableStateOf(Screen.Home) }
                val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (granted) vm.start()
                }
                BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

                when (screen) {
                    Screen.Home -> HomeScreen(
                        vm = vm,
                        onTalk = {
                            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            if (granted) vm.start() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onSettings = { screen = Screen.Settings },
                        onEval = { screen = Screen.Eval },
                    )
                    Screen.Settings -> SettingsScreen(vm) { screen = Screen.Home }
                    Screen.Eval -> EvalScreen(vm) { screen = Screen.Home }
                }
            }
        }
    }
}
