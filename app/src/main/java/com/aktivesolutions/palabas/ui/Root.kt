package com.aktivesolutions.palabas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.aktivesolutions.palabas.PalabasApp

@Composable
fun PalabasRoot(app: PalabasApp) {
    val programme by app.screening.programme.collectAsStateWithLifecycle()
    val address by app.network.address.collectAsStateWithLifecycle()
    val port by app.port.collectAsStateWithLifecycle()

    // Each time the app comes to the front, since a TV can leave it in memory for weeks.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { app.updates.check() } }

    PalabasTheme {
        Box(Modifier.fillMaxSize().background(Curtain)) {
            val now = programme.now
            if (now == null) {
                val url = address?.let { ip -> port?.let { "http://$ip:$it/${app.key}" } }
                HomeScreen(url, online = address != null, next = programme.next, updates = app.updates) { app.screening.advance(null) }
            } else {
                BackHandler { app.screening.stop() }
                // Each showing gets its own player and fresh state.
                key(now.id) {
                    PlayerScreen(app.http, now, programme.next.firstOrNull()) { app.screening.advance(now) }
                }
            }
        }
    }
}
