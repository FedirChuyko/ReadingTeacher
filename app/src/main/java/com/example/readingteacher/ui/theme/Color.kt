package com.example.readingteacher.ui.theme

import androidx.compose.ui.graphics.Color

object KidColors {
    val Red = Color(0xFFFF5A5F)
    val Orange = Color(0xFFFF9F1C)
    val Yellow = Color(0xFFFFC93C)
    val Green = Color(0xFF20B486)
    val Blue = Color(0xFF4D96FF)
    val Purple = Color(0xFF9B5DE5)
    val Pink = Color(0xFFF15BB5)

    val Ink = Color(0xFF2B2D42)
    val Cream = Color(0xFFFFF8EC)

    val Rainbow = listOf(Red, Orange, Yellow, Green, Blue, Purple, Pink)

    /** Colors with enough contrast against white, for letters drawn on white cards. */
    val OnWhite = listOf(Red, Orange, Green, Blue, Purple, Pink)
}
