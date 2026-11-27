package com.jarvis.wardrobe

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Paper = Color(0xFFF3EFE7)
val PaperRaised = Color(0xFFFBF8F2)
val Ink = Color(0xFF161513)
val InkSoft = Color(0xFF6A645C)
val Seal = Color(0xFF7A2E2A)
val Moss = Color(0xFF1E3A32)

val DisplayFont = FontFamily(
    Font(R.font.fraunces_light, FontWeight.Light),
    Font(R.font.fraunces_regular, FontWeight.Normal),
    Font(R.font.fraunces_italic, FontWeight.Normal, FontStyle.Italic),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val SongFont = FontFamily(
    Font(
        R.font.noto_serif_sc,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(460)),
    ),
)

val SansFont = FontFamily(
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
)

@Composable
fun Modifier.paperSurface(): Modifier {
    val grain = ImageBitmap.imageResource(R.drawable.paper_grain)
    val brush = remember(grain) {
        ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated))
    }
    return this.background(Paper).then(Modifier.background(brush))
}

@Composable
fun WardrobeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            background = Paper,
            surface = PaperRaised,
            onBackground = Ink,
            onSurface = Ink,
            primary = Ink,
            onPrimary = Paper,
            secondary = Seal,
            tertiary = Moss,
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Light, fontSize = 108.sp, lineHeight = 100.sp, letterSpacing = (-2).sp),
            headlineMedium = TextStyle(fontFamily = SongFont, fontSize = 32.sp, lineHeight = 40.sp),
            titleLarge = TextStyle(fontFamily = SongFont, fontSize = 24.sp, lineHeight = 32.sp),
            titleMedium = TextStyle(fontFamily = SongFont, fontSize = 18.sp, lineHeight = 26.sp),
            bodyLarge = TextStyle(fontFamily = SongFont, fontSize = 16.sp, lineHeight = 26.sp),
            bodyMedium = TextStyle(fontFamily = SongFont, fontSize = 14.sp, lineHeight = 22.sp),
            labelLarge = TextStyle(fontFamily = SongFont, fontSize = 16.sp),
        ),
        content = content,
    )
}
