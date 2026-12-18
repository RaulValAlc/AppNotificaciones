package es.personal.recordatorios.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import es.personal.recordatorios.R

// Fuentes variables incluidas en el APK (licencia OFL, ver carpeta /licenses): no se descarga nada.
@OptIn(ExperimentalTextApi::class)
private fun variableFont(resId: Int, weight: FontWeight) =
    Font(resId, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

/** Títulos y cifras. */
val DisplayFamily = FontFamily(
    variableFont(R.font.bricolage_grotesque, FontWeight.SemiBold),
    variableFont(R.font.bricolage_grotesque, FontWeight.Bold),
)

/** Texto general. */
val BodyFamily = FontFamily(
    variableFont(R.font.figtree, FontWeight.Normal),
    variableFont(R.font.figtree, FontWeight.Medium),
    variableFont(R.font.figtree, FontWeight.SemiBold),
)

internal val AppTypography = Typography().run {
    fun TextStyle.display(weight: FontWeight = FontWeight.Bold) =
        copy(fontFamily = DisplayFamily, fontWeight = weight, letterSpacing = (-0.5).sp)

    fun TextStyle.body(weight: FontWeight = FontWeight.Normal) =
        copy(fontFamily = BodyFamily, fontWeight = weight, letterSpacing = 0.sp)

    Typography(
        displayLarge = displayLarge.display().copy(fontSize = 68.sp, lineHeight = 68.sp, letterSpacing = (-2).sp),
        displayMedium = displayMedium.display(),
        displaySmall = displaySmall.display().copy(letterSpacing = (-1).sp),
        headlineLarge = headlineLarge.display(),
        headlineMedium = headlineMedium.display(),
        headlineSmall = headlineSmall.display(FontWeight.SemiBold),
        titleLarge = titleLarge.display(FontWeight.SemiBold),
        titleMedium = titleMedium.body(FontWeight.SemiBold).copy(fontSize = 17.sp),
        titleSmall = titleSmall.body(FontWeight.SemiBold).copy(fontSize = 15.sp),
        bodyLarge = bodyLarge.body().copy(fontSize = 17.sp, lineHeight = 23.sp),
        bodyMedium = bodyMedium.body().copy(fontSize = 15.sp, lineHeight = 21.sp),
        bodySmall = bodySmall.body().copy(fontSize = 13.sp),
        labelLarge = labelLarge.body(FontWeight.SemiBold).copy(fontSize = 15.sp),
        labelMedium = labelMedium.body(FontWeight.SemiBold).copy(fontSize = 13.sp),
        labelSmall = labelSmall.body(FontWeight.SemiBold),
    )
}
