package dev.alexjl.samazama.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import dev.alexjl.samazama.R

private val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private fun googleFontFamily(name: String, vararg weights: FontWeight) =
    FontFamily(weights.map { Font(googleFont = GoogleFont(name), fontProvider = provider, weight = it) })

private val SansFontFamily = googleFontFamily(
    "M PLUS 2",
    FontWeight.Normal,
    FontWeight.Medium,
    FontWeight.Bold
)

val SerifFontFamily = googleFontFamily(
    "Noto Serif JP",
    FontWeight.Normal,
    FontWeight.Medium,
    FontWeight.SemiBold,
    FontWeight.Bold
)

private val Default = Typography()

private fun TextStyle.sans() = copy(fontFamily = SansFontFamily, letterSpacing = 0.sp)

val Typography = Typography(
    displayLarge = Default.displayLarge.sans(),
    displayMedium = Default.displayMedium.sans(),
    displaySmall = Default.displaySmall.sans(),
    headlineLarge = Default.headlineLarge.sans(),
    headlineMedium = Default.headlineMedium.sans(),
    headlineSmall = Default.headlineSmall.sans(),
    titleLarge = Default.titleLarge.sans(),
    titleMedium = Default.titleMedium.sans(),
    titleSmall = Default.titleSmall.sans(),
    bodyLarge = Default.bodyLarge.sans(),
    bodyMedium = Default.bodyMedium.sans(),
    bodySmall = Default.bodySmall.sans(),
    labelLarge = Default.labelLarge.sans(),
    labelMedium = Default.labelMedium.sans(),
    labelSmall = Default.labelSmall.sans(),
)
