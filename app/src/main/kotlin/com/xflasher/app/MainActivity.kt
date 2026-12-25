package com.xflasher.app

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.xflasher.app.ui.XFlasherApp

class MainActivity : AppCompatActivity() {
    private val controller by viewModels<AppController>()

    override fun attachBaseContext(base: Context) {
        Lang.restore(base)
        super.attachBaseContext(base)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Lang.init(this)
        supportActionBar?.hide()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        setContent {
            XFlasherTheme {
                SelectionHost { XFlasherApp(controller) }
            }
        }
    }
}
