package com.metrolist.android

import android.app.Activity
import com.metrolist.android.utils.isAndroidTv
import com.metrolist.shared.settings.Settings

internal fun Activity.exitApp() {
    if (isAndroidTv() && Settings.shared.stopMusicOnTaskClear) {
        finishAndRemoveTask()
    } else {
        finish()
    }
}
