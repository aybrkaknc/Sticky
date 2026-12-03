package com.aybrkaknc.sticky.preferences

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.aybrkaknc.sticky.GlobalPreferencesHolder
import com.aybrkaknc.sticky.R

object ThemePreferences : GlobalPreferencesHolder() {
    var theme by enum(Theme.SYSTEM)
    var isDynamic by boolean(false)

    enum class Theme(val displayName: @Composable () -> String) {
        SYSTEM(displayName = { stringResource(R.string.theme_system) }),
        LIGHT(displayName = { stringResource(R.string.theme_light) }),
        DARK(displayName = { stringResource(R.string.theme_dark) })
    }
}
