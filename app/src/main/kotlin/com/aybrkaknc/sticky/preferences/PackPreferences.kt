package com.aybrkaknc.sticky.preferences

import com.aybrkaknc.sticky.GlobalPreferencesHolder

object PackPreferences : GlobalPreferencesHolder() {
    /** The author of the last pack that was made, offered again for the next one. */
    var lastPublisher by string("")

    /** Whether the home page shows the GIF tab instead of the sticker tab. */
    var gifTab by boolean(false)

    /** Emojis picked last, newest first, separated by spaces. */
    var recentEmojis by string("")
}
