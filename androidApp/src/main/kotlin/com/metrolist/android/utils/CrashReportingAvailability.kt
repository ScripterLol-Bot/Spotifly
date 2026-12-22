package com.metrolist.android.utils

import com.metrolist.android.BuildConfig
import com.metrolist.shared.utils.isCrashReportingAvailable

internal fun isAndroidCrashReportingAvailable(): Boolean = BuildConfig.FLAVOR != "foss" && isCrashReportingAvailable()
