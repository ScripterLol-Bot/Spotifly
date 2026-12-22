package com.metrolist.shared

import com.metrolist.shared.utils.isCrashReportingAvailable

fun iosSentryRelease(): String = "com.metrolist.ios@${BuildConfig.APP_VERSION}"

fun iosCrashReportingAvailable(): Boolean = isCrashReportingAvailable()
