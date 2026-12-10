package com.rommdroid.data

/**
 * Builds a RomMDroid system for any platform RomM has that isn't built in, so every system on
 * the server shows up. Games on these systems open in an emulator app chosen by the player.
 */
object RommPlatforms {
    fun create(slug: String, fsSlug: String, name: String, maker: String?, year: Int?, category: String?, generation: Int?): Platform {
        val handheld = category?.contains("portable", true) == true || category?.contains("handheld", true) == true
        val (primary, secondary, accent) = colours(maker, slug)
        val formFactor = when {
            handheld -> FormFactor.HANDHELD_WIDE
            (generation ?: 0) >= 5 -> FormFactor.DISC_CONSOLE
            else -> FormFactor.CONSOLE
        }
        return Platform(
            id = "romm-" + slug.lowercase().replace(Regex("[^a-z0-9]+"), "-"),
            name = name.ifBlank { slug },
            shortName = shortName(name.ifBlank { slug }),
            maker = maker.orEmpty(),
            year = year ?: 0,
            core = null,
            extensions = emptySet(),
            aliases = setOf(slug.lowercase(), fsSlug.lowercase()),
            primary = primary, secondary = secondary, accent = accent,
            formFactor = formFactor,
            pad = PadStyle.GENERIC,
            media = if (formFactor == FormFactor.DISC_CONSOLE) MediaStyle.DISC else MediaStyle.CART_SMS,
            bits = generation?.let { "GEN $it" } ?: if (handheld) "HANDHELD" else "CONSOLE",
            coreNote = "Opens in an emulator app you choose.",
            fromRomm = true,
        )
    }

    /** "Atari 7800" -> "A7800", "Neo Geo CD" -> "NGC", "Vectrex" -> "VECTR". */
    fun shortName(name: String): String {
        val words = name.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotBlank() }
        val short = words.joinToString("") { w -> if (w.all { it.isDigit() }) w else w.first().uppercase() }
        return (if (words.size >= 2 && short.length in 2..6) short else name.filter { it.isLetterOrDigit() }.take(5)).uppercase()
    }

    /** Body, shell and accent colours in the maker's usual style. */
    private fun colours(maker: String?, slug: String): Triple<Long, Long, Long> = when {
        maker?.contains("sony", true) == true -> Triple(0xFF15171C, 0xFF2A2E38, 0xFF2F5BD3)
        maker?.contains("nintendo", true) == true -> Triple(0xFF8C8C96, 0xFFBDBDC6, 0xFFE60012)
        maker?.contains("sega", true) == true -> Triple(0xFF15151A, 0xFF2C2C33, 0xFF1E6BFF)
        maker?.contains("microsoft", true) == true -> Triple(0xFF101410, 0xFF243024, 0xFF52B043)
        maker?.contains("atari", true) == true -> Triple(0xFF3E2723, 0xFF5D4037, 0xFFFF9800)
        maker?.contains("nec", true) == true -> Triple(0xFFE3E3E3, 0xFFF5F5F5, 0xFFFF6F00)
        maker?.contains("snk", true) == true -> Triple(0xFF1C2A5A, 0xFF2E4384, 0xFFFFD54F)
        maker?.contains("bandai", true) == true -> Triple(0xFF2F6F5E, 0xFF3F907A, 0xFFFFEB3B)
        else -> {
            val h = (((slug.hashCode() % 360) + 360) % 360).toFloat()
            val accent = android.graphics.Color.HSVToColor(floatArrayOf(h, 0.65f, 0.95f)).toLong() and 0xFFFFFFFFL
            Triple(0xFF1E2030, 0xFF33364A, accent)
        }
    }
}
