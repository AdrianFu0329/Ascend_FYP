package com.tsc.ascend.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tsc.ascend.R

val MerriweatherSans = FontFamily(Font(R.font.merriweather_sans_semibold, FontWeight.SemiBold))

private fun style(size: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = MerriweatherSans, fontSize = size.sp, fontWeight = weight)

// Sizes follow the Flutter theme (main.dart); Material roles map onto them.
val AscendTypography = Typography(
    titleLarge = style(24, FontWeight.Bold),
    titleMedium = style(16, FontWeight.Bold),
    titleSmall = style(13),
    bodyLarge = style(16, FontWeight.Bold),
    bodyMedium = style(14),
    bodySmall = style(11),
    labelLarge = style(14, FontWeight.SemiBold),
    labelMedium = style(12),
    labelSmall = style(9),
)
