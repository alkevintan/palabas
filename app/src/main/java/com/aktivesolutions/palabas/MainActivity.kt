package com.aktivesolutions.palabas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.aktivesolutions.palabas.ui.PalabasRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PalabasRoot(application as PalabasApp) }
    }

    override fun onStart() {
        super.onStart()
        (application as PalabasApp).openDoors()
    }

    override fun onStop() {
        (application as PalabasApp).closeDoors()
        super.onStop()
    }
}
