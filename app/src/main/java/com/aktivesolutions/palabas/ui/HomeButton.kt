package com.aktivesolutions.palabas.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

/** [focused] asks for the remote's focus when the button appears. */
@Composable
fun HomeButton(label: String, focused: Boolean, onClick: () -> Unit) {
    val requester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        // Coming back from the player, the first tries can land before its screen has let go of the focus.
        if (focused) repeat(10) {
            if (hasFocus) return@LaunchedEffect
            runCatching { requester.requestFocus() }
            delay(100)
        }
    }
    Button(
        onClick = onClick,
        modifier = Modifier.padding(top = 20.dp).focusRequester(requester).onFocusChanged { hasFocus = it.hasFocus },
        colors = ButtonDefaults.colors(
            containerColor = Frame, contentColor = Lightbox,
            focusedContainerColor = Bulb, focusedContentColor = Curtain,
        ),
    ) {
        Text(
            label, style = MaterialTheme.typography.labelLarge, color = LocalContentColor.current,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
