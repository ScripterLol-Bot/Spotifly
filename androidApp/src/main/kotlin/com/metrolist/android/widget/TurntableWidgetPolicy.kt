package com.metrolist.android.widget

internal fun turntableWidgetPadding(
    width: Int,
    height: Int,
): Pair<Float, Float> {
    val side = minOf(width, height)
    return 4 + (width - side) / 2f to 4 + (height - side) / 2f
}

internal fun expressiveIconPadding(
    width: Int,
    height: Int,
): Pair<Float, Float>? {
    val row = (minOf(width, height) - 16) / 2f
    if (row <= 0f) return null
    return row * (1f - 34f / 72f) / 2f to row * (1f - 28f / 72f) / 2f
}
