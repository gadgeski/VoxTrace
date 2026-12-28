package com.gadgeski.voxtrace.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Typography = Typography(
    headlineMedium = TextStyle(
        fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp,
    ),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace, fontSize = 12.sp, letterSpacing = 1.sp,
    ),
)
