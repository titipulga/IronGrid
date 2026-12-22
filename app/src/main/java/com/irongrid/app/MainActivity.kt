package com.irongrid.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.irongrid.app.timer.RestTimerNotifications
import com.irongrid.app.ui.IronGridRoot
import com.irongrid.app.ui.theme.IronGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContent { IronGridTheme { IronGridRoot() } }
    }

    override fun onResume() {
        super.onResume()
        RestTimerNotifications.cancelFinished(this)
    }
}
