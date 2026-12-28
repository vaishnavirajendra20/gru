package com.gru.app.ui.common

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

private val WEIGHTS = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

@OptIn(ExperimentalTextApi::class)
private fun variable(resource: Int) =
    FontFamily(
        WEIGHTS.map { Font(resource, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight))) },
    )

/** The app's face (SIL Open Font License; the licence is in assets/licences). */
val Inter: FontFamily = variable(R.font.inter)

/** For what is technical: model particulars and counting clocks (SIL Open Font License). */
val Mono: FontFamily = variable(R.font.jetbrains_mono)
