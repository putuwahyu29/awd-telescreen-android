package com.awd.telescreen.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Palet sinematik gelap dengan teks kontras tinggi (putih kebiruan terang,
// bukan abu gelap) supaya terbaca jelas di TV maupun HP.
// Palet netral tenang ala YouTube: latar gelap netral di TV, terang/gelap
// mengikuti tema di HP, satu aksen biru. Tanpa gradasi dan warna mencolok.
object Palette {
    val Background = Color(0xFF0F0F0F)
    val Surface = Color(0xFF181818)
    val SurfaceVariant = Color(0xFF272727)
    val OnBackground = Color(0xFFF1F1F1)
    val OnSurface = Color(0xFFF1F1F1)
    val OnSurfaceVariant = Color(0xFFAAAAAA)
    val Primary = Color(0xFF3EA6FF)
    val OnPrimary = Color(0xFF0F0F0F)
    val Secondary = Color(0xFF3EA6FF)
    val Tertiary = Color(0xFFAAAAAA)
    val Error = Color(0xFFFF8A80)
    val Outline = Color(0xFF3D3D3D)
}

private val DarkScheme = darkColorScheme(
    primary = Palette.Primary,
    onPrimary = Palette.OnPrimary,
    secondary = Palette.Secondary,
    onSecondary = Palette.OnPrimary,
    tertiary = Palette.Tertiary,
    onTertiary = Color(0xFF0F0F0F),
    background = Palette.Background,
    onBackground = Palette.OnBackground,
    surface = Palette.Surface,
    onSurface = Palette.OnSurface,
    surfaceVariant = Palette.SurfaceVariant,
    onSurfaceVariant = Palette.OnSurfaceVariant,
    outline = Palette.Outline,
    error = Palette.Error,
    onError = Color(0xFF3A0A08)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF065FD4),
    onPrimary = Color.White,
    secondary = Color(0xFF065FD4),
    onSecondary = Color.White,
    tertiary = Color(0xFF606060),
    onTertiary = Color.White,
    background = Color.White,
    onBackground = Color(0xFF0F0F0F),
    surface = Color.White,
    onSurface = Color(0xFF0F0F0F),
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF606060),
    outline = Color(0xFFD9D9D9),
    error = Color(0xFFB3261E),
    onError = Color.White
)

/**
 * Tipografi per faktor bentuk. HP setara YouTube Android (judul video 15sp,
 * metadata 12sp, judul layar 22sp); TV 10-foot jauh lebih besar.
 */
private fun typographyFor(formFactor: FormFactor): Typography = when (formFactor) {
    FormFactor.PHONE -> Typography(
        displaySmall = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
        headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
        headlineSmall = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
        titleLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp),
        titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
    )
    FormFactor.TABLET -> Typography(
        displaySmall = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp),
        headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
        headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
        titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
    )
    FormFactor.TV -> Typography(
        displaySmall = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, lineHeight = 46.sp),
        headlineMedium = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp),
        headlineSmall = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
        titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
        titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, lineHeight = 24.sp),
        bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
    )
}

/** Bahasa UI saat ini ("id"/"en") untuk helper terjemahan t(). */
val LocalLanguage = staticCompositionLocalOf { "id" }
val LocalStrings = staticCompositionLocalOf { stringsFor("id") }
val LocalIsTv = staticCompositionLocalOf { false }
val LocalFormFactor = staticCompositionLocalOf { FormFactor.PHONE }

/** Terjemahan ringkas dua bahasa untuk fitur tambahan. */
fun t(language: String, id: String, en: String): String = if (language == "en") en else id

@Composable
fun TeleScreenTheme(
    themeMode: String,
    isTv: Boolean,
    language: String,
    content: @Composable () -> Unit
) {
    // TV selalu gelap sinematik; HP mengikuti pilihan pengguna.
    val dark = when {
        isTv -> true
        themeMode == "light" -> false
        themeMode == "system" -> isSystemInDarkTheme()
        else -> true
    }
    val formFactor = formFactorFor(LocalConfiguration.current.screenWidthDp, isTv)
    CompositionLocalProvider(
        LocalLanguage provides language,
        LocalStrings provides stringsFor(language),
        LocalIsTv provides isTv,
        LocalFormFactor provides formFactor
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = typographyFor(formFactor),
            content = content
        )
    }
}
