package com.rommdroid.data

/** The blocks on the Home screen, which the player can reorder and hide. */
enum class HomeSection(val title: String, val hint: String) {
    CONTINUE("Continue playing", "Your last game, with a Play button"),
    STATS("Library stats", "Games, on device and in RomM counts"),
    RETROACHIEVEMENTS("RetroAchievements", "Your profile card (when signed in)"),
    LIST_SHORTCUTS("Favourites & To Play buttons", "Shortcuts to both lists"),
    FAVOURITES("Favourites", "Row of your favourite games"),
    TO_PLAY("To Play", "Row of games you want to play"),
    RECENT("Recently played", "Games you played lately"),
    SYSTEMS("Systems", "Console cards"),
    NEW_ON_ROMM("New on RomM", "Latest additions to your server"),
    ON_DEVICE("On this device", "Downloads and folder games");

    companion object {
        val defaultOrder = entries.toList()

        /** Saved order, ignoring unknown names, with any sections added in later versions at the end. */
        fun resolve(saved: List<String>): List<HomeSection> {
            val known = saved.mapNotNull { n -> entries.firstOrNull { it.name == n } }.distinct()
            return known + entries.filter { it !in known }
        }
    }
}
