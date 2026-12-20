package com.example.cozyfishing

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.example.cozyfishing.mobile.MobileFishingScreen
import com.example.cozyfishing.shared.FishingEngine

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = FishingEngine(lifecycleScope)
        setContent { MobileFishingScreen(engine) }
    }
}
