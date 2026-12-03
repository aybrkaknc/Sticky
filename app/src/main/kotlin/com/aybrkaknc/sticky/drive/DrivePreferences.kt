package com.aybrkaknc.sticky.drive

import com.aybrkaknc.sticky.GlobalPreferencesHolder

object DrivePreferences : GlobalPreferencesHolder() {
    var connected by boolean(false)
    var autoBackup by boolean(false)
    var useMobileData by boolean(false)
    var lastSync by long(0L)
    var lastError by string("")
}
