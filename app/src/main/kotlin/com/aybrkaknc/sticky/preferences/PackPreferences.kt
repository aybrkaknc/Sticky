package com.aybrkaknc.sticky.preferences

import com.aybrkaknc.sticky.GlobalPreferencesHolder

object PackPreferences : GlobalPreferencesHolder() {
    /** The author of the last pack that was made, offered again for the next one. */
    var lastPublisher by string("")

    /** The home page tab shown last: stickers, GIFs or packs. */
    var homeTab by int(0)

    /** Emojis picked last, newest first, separated by spaces. */
    var recentEmojis by string("")
}
