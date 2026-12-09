package com.mybudget.cashflow

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

val BgMain = Color(0xFF0D1117)
val BgCard = Color(0xFF161B22)
val BgCardHover = Color(0xFF21262D)
val BgInput = Color(0xFF0B0F15)
val BorderColor = Color(0xFF30363D)
val TextPrimary = Color(0xFFF0F6FC)
val TextSecondary = Color(0xFF8B949E)
val AccentGreen = Color(0xFF3FB950)
val AccentGreenDim = Color(0x263FB950) // rgba(63, 185, 80, 0.15)
val AccentRed = Color(0xFFFF3B5C)
val AccentRedDim = Color(0x26FF3B5C)
val AccentBlue = Color(0xFF58A6FF)

val CashFlowDarkColorScheme = darkColorScheme(
    primary = AccentGreen,
    onPrimary = Color.Black,
    secondary = AccentBlue,
    background = BgMain,
    onBackground = TextPrimary,
    surface = BgCard,
    onSurface = TextPrimary,
    outline = BorderColor,
    error = AccentRed
)
