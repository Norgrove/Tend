package com.norgrove.tend.design

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.norgrove.tend.design.tokens.tendTypography

/** Young Serif: one weight only, so it's never set bold. */
val YoungSerif = FontFamily(Font(R.font.young_serif_regular, FontWeight.Normal))

/** Figtree, bundled so it works offline. */
val Figtree = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
)

val TendTypography: Typography = tendTypography(display = YoungSerif, sans = Figtree)

/** Tabular figures, so changing times don't jitter. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
