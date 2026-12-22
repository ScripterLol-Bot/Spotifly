package com.metrolist.shared.ui.utils

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shader
import coil3.Image
import coil3.request.ImageRequest

internal expect fun ImageRequest.Builder.configurePreparedArtwork(): ImageRequest.Builder

expect fun Image.toImageBitmap(): ImageBitmap

internal expect fun ImageBitmap.markPixelsImmutable()

internal expect fun ImageBitmap.filteredImageShader(): Shader?

internal expect fun pixelsToImageBitmap(
    pixels: IntArray,
    width: Int,
    height: Int,
): ImageBitmap
