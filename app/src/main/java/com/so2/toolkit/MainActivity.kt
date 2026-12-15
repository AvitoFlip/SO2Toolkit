package com.so2.toolkit

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private lateinit var state: ToolkitState

    private val binderReceived = Shizuku.OnBinderReceivedListener { runOnUiThread { state.onShizukuChanged() } }
    private val binderDead = Shizuku.OnBinderDeadListener { runOnUiThread { state.onShizukuChanged() } }
    private val permResult = Shizuku.OnRequestPermissionResultListener { _, _ ->
        runOnUiThread { state.onShizukuChanged() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge: контент рисуется под системными панелями.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false

        state = ToolkitState(this)

        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceived)
            Shizuku.addBinderDeadListener(binderDead)
            Shizuku.addRequestPermissionResultListener(permResult)
        } catch (t: Throwable) {
            state.toast("Shizuku: ${t.message}")
        }

        setContent { ToolkitApp(state) }
    }

    override fun onResume() {
        super.onResume()
        state.onResume()
    }

    override fun onDestroy() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
            Shizuku.removeRequestPermissionResultListener(permResult)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }
}
