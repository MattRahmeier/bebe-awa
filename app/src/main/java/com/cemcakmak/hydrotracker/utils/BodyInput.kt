package com.cemcakmak.hydrotracker.utils

/** Accepts "62,5" or "62.5"; null when not a number inside [min]..[max]. */
fun parseBody(text: String, min: Double, max: Double): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in min..max }
