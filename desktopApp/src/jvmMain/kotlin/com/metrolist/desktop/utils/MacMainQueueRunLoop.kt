package com.metrolist.desktop.utils

import com.metrolist.shared.utils.Logger
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer

@Suppress("FunctionName")
private interface CoreFoundation : Library {
    fun CFRunLoopGetMain(): Pointer?

    fun CFStringCreateWithCString(
        allocator: Pointer?,
        string: String,
        encoding: Int,
    ): Pointer?

    fun CFRunLoopAddCommonMode(
        runLoop: Pointer?,
        mode: Pointer?,
    )
}

private const val CF_STRING_ENCODING_UTF8 = 0x08000100

fun allowMainQueueInAwtRunLoop() {
    runCatching {
        val cf = Native.load("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation", CoreFoundation::class.java)
        val mode =
            checkNotNull(cf.CFStringCreateWithCString(null, "AWTRunLoopMode", CF_STRING_ENCODING_UTF8)) {
                "CFStringCreateWithCString returned null"
            }
        cf.CFRunLoopAddCommonMode(cf.CFRunLoopGetMain(), mode)
    }.onFailure { Logger.w("MacMainQueueRunLoop", "Could not add AWTRunLoopMode to common modes", it) }
}
