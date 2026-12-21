package com.tvpdf.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpdf.app.AppViewModel
import com.tvpdf.app.Screen
import kotlinx.coroutines.delay

@Composable
fun Root(vm: AppViewModel, onPick: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Bg)) {
        when (val s = vm.screen) {
            Screen.Home -> HomeScreen(vm, onPick)
            is Screen.Browser -> BrowserScreen(vm, s.focusSearch, onPick)
            Screen.Settings -> SettingsScreen(vm)
            Screen.Viewer -> ViewerScreen(vm)
        }
        if (vm.loading) {
            Box(Modifier.fillMaxSize().background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
                Text("Opening…", style = MaterialTheme.typography.titleLarge, color = TextMain)
            }
        }
        vm.error?.let { msg ->
            LaunchedEffect(msg) { delay(6000); vm.error = null }
            Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.BottomCenter) {
                Text(
                    msg,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.background(Color(0xFFB3261E), RoundedCornerShape(12.dp)).padding(20.dp)
                )
            }
        }
    }
}
