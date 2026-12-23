package com.aktivesolutions.palabas.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import com.aktivesolutions.palabas.R

/** A cinema front at night: curtain red, marquee bulbs, a lit sign. Also in assets/phone.html and tools/Marquee.java. */
val Curtain = Color(0xFF2A0A12)
val Frame = Color(0xFF5C1524)
val Bulb = Color(0xFFFFC247)
val Lightbox = Color(0xFFFFF6E0)
val Soft = Color(0xFFD9B8A8)
val Gutter = 48.dp

private val Body = FontFamily(Font(R.font.barlow_regular), Font(R.font.barlow_semibold, FontWeight.SemiBold))
private val Condensed = FontFamily(Font(R.font.barlow_condensed_bold, FontWeight.Bold))

@Composable
fun PalabasTheme(content: @Composable () -> Unit) {
    val title = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, color = Lightbox)
    val body = TextStyle(fontFamily = Body, color = Lightbox)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Bulb, onPrimary = Curtain, background = Curtain, onBackground = Lightbox,
            surface = Frame, onSurface = Lightbox, onSurfaceVariant = Soft,
        ),
        typography = Typography(
            displayMedium = title.copy(fontSize = 52.sp, lineHeight = 54.sp),
            titleLarge = title.copy(fontSize = 28.sp, lineHeight = 32.sp),
            bodyLarge = body.copy(fontSize = 20.sp, lineHeight = 28.sp),
            bodyMedium = body.copy(fontSize = 16.sp, lineHeight = 22.sp),
            labelLarge = body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        ),
        content = content,
    )
}
