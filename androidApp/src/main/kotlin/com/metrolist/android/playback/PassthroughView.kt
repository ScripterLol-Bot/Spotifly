package com.metrolist.android.playback

import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer

internal class PassthroughView {
    private var source: ByteBuffer? = null
    private var view = AudioProcessor.EMPTY_BUFFER

    fun of(input: ByteBuffer): ByteBuffer {
        if (source !== input || view.order() != input.order()) {
            source = input
            view = input.duplicate().order(input.order())
        } else {
            view.clear()
            view.limit(input.limit())
            view.position(input.position())
        }
        return view
    }

    fun reset() {
        source = null
        view = AudioProcessor.EMPTY_BUFFER
    }
}
