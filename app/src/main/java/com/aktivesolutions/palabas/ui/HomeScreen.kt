package com.aktivesolutions.palabas.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aktivesolutions.palabas.Showing
import com.aktivesolutions.palabas.update.Updates
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

@Composable
fun HomeScreen(url: String?, online: Boolean, next: List<Showing>, updates: Updates, onPlayNext: () -> Unit) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = Gutter, vertical = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(Gutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Scan to play a Google Drive video", style = MaterialTheme.typography.displayMedium)
            Text(
                "Your phone needs to be on the same Wi-Fi as this TV. Paste a link shared as \"Anyone with the link\".",
                style = MaterialTheme.typography.bodyLarge, color = Soft, modifier = Modifier.padding(top = 16.dp),
            )
            if (url != null) {
                Text("Or type this address", style = MaterialTheme.typography.bodyMedium, color = Soft, modifier = Modifier.padding(top = 24.dp))
                Text(url.removePrefix("http://"), style = MaterialTheme.typography.titleLarge, color = Bulb)
            }
            next.firstOrNull()?.let { PlayNext(it, next.size - 1, onPlayNext) }
            UpdateOffer(updates, focused = next.isEmpty())
        }
        Marquee {
            when {
                url != null -> QrCode(url)
                online -> Notice("Getting ready...")
                else -> Notice("This TV is offline. Connect it to your Wi-Fi and the code will appear here.")
            }
        }
    }
}

@Composable
private fun PlayNext(first: Showing, more: Int, onClick: () -> Unit) =
    HomeButton("Play ${first.video.title}" + if (more > 0) " (+$more more)" else "", focused = true, onClick = onClick)

/** The bulb-lined sign that holds the QR code. */
@Composable
private fun Marquee(content: @Composable () -> Unit) {
    val edge = 28.dp
    Box(
        Modifier.background(Frame, RoundedCornerShape(edge)).drawBehind {
            val e = edge.toPx()
            val bulbs = 12
            val step = (size.width - e) / (bulbs - 1)
            for (i in 0 until bulbs) {
                val at = e / 2 + i * step
                for (centre in listOf(Offset(at, e / 2), Offset(at, size.height - e / 2), Offset(e / 2, at), Offset(size.width - e / 2, at))) {
                    drawCircle(Bulb, e * 0.18f, centre)
                }
            }
        }.padding(edge),
    ) {
        Box(Modifier.size(328.dp).background(Lightbox), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleLarge, color = Curtain,
        textAlign = TextAlign.Center, modifier = Modifier.padding(28.dp),
    )
}

@Composable
private fun QrCode(text: String) {
    // The cream panel is the quiet zone, so the code itself has no margin.
    val matrix = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0)) }
    Canvas(Modifier.size(264.dp).semantics { contentDescription = "QR code for $text" }) {
        // Whole pixels, so no seams show between the squares.
        val cell = kotlin.math.floor(size.width / matrix.width)
        val inset = kotlin.math.floor((size.width - cell * matrix.width) / 2)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix.get(x, y)) drawRect(Curtain, Offset(inset + x * cell, inset + y * cell), Size(cell, cell))
        }
    }
}
