package com.aktivesolutions.palabas.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aktivesolutions.palabas.update.Updates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** A button on the QR screen when a newer version is published; nothing otherwise. */
@Composable
fun UpdateOffer(updates: Updates, focused: Boolean) {
    val available by updates.available.collectAsStateWithLifecycle()
    val failure by updates.failure.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var percent by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val release = available ?: return

    HomeButton(percent?.let { "Downloading $it%" } ?: "Update to ${release.versionName}", focused) {
        if (percent != null) return@HomeButton
        error = null
        percent = 0
        scope.launch {
            try {
                updates.install(updates.download(release) { percent = it })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Check the network and try again."
            }
            percent = null
        }
    }
    (error ?: failure)?.let {
        Text(
            "The update didn't install. $it", style = MaterialTheme.typography.bodyMedium, color = Bulb,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
