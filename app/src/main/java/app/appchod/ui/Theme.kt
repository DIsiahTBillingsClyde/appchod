package app.appchod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Sticker-zine palette, carried over from the web prototype. */
@Immutable
data class AppColors(
    val paper: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val pink: Color,
    val yellow: Color,
    val blue: Color,
    val onBlue: Color,
    val mint: Color,
    val shadow: Color,
    /** Always-dark text for use on the bright accent colours. */
    val onAccent: Color = Color(0xFF17131F),
) {
    val avatar: List<Color> get() = listOf(pink, yellow, mint, blue)
}

val LightColors = AppColors(
    paper = Color(0xFFEEEDF7), card = Color.White, ink = Color(0xFF17131F), muted = Color(0xFF615C74),
    pink = Color(0xFFFF3D8B), yellow = Color(0xFFFFD60A), blue = Color(0xFF2F5BFF), onBlue = Color.White,
    mint = Color(0xFF2ED3A0), shadow = Color(0xFF17131F),
)

val DarkColors = AppColors(
    paper = Color(0xFF14111B), card = Color(0xFF211C2C), ink = Color(0xFFF2EFFC), muted = Color(0xFFA49EBA),
    pink = Color(0xFFFF5C9E), yellow = Color(0xFFFFD60A), blue = Color(0xFF6F8CFF), onBlue = Color(0xFF0E0B14),
    mint = Color(0xFF3BE0AE), shadow = Color.Black,
)

val LocalAppColors = staticCompositionLocalOf { LightColors }

object Appchod {
    val colors: AppColors @Composable get() = LocalAppColors.current
}

@Composable
fun AppchodTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(primary = c.pink, background = c.paper, surface = c.card, onBackground = c.ink, onSurface = c.ink)
    } else {
        lightColorScheme(primary = c.pink, background = c.paper, surface = c.card, onBackground = c.ink, onSurface = c.ink)
    }
    CompositionLocalProvider(LocalAppColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Hard ink border with an offset "printed sticker" shadow. */
fun Modifier.inked(
    background: Color,
    ink: Color,
    shadow: Color,
    shape: Shape = RoundedCornerShape(14.dp),
    radius: Dp = 14.dp,
    shadowOffset: Dp = 3.dp,
): Modifier = this
    .drawBehind {
        val o = shadowOffset.toPx()
        drawRoundRect(shadow, topLeft = Offset(o, o), size = size, cornerRadius = CornerRadius(radius.toPx()))
    }
    .background(background, shape)
    .border(BorderStroke(2.dp, ink), shape)

@Composable
fun InkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Appchod.colors.card,
    textColor: Color = Appchod.colors.ink,
    enabled: Boolean = true,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
) {
    val c = Appchod.colors
    Box(
        modifier = modifier
            .inked(if (enabled) background else c.paper, c.ink, c.shadow, RoundedCornerShape(12.dp), 12.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) textColor else c.muted, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = Appchod.colors.muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.sp,
    )
}
