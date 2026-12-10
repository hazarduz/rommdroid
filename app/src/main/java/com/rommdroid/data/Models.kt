package com.rommdroid.data

import kotlinx.serialization.Serializable

enum class GameSource { LOCAL, ROMM }

@Serializable
data class Game(
    /** Stable key: "local:<uri>" or "romm:<id>". */
    val key: String,
    val title: String,
    val platformId: String,
    val source: GameSource,
    /** Local: SAF document URI. RomM: null until downloaded. */
    val localUri: String? = null,
    val fileName: String,
    val sizeBytes: Long = 0,
    val rommId: Int? = null,
    val coverUrl: String? = null,
    val summary: String? = null,
    val year: Int? = null,
    val genres: List<String> = emptyList(),
    val regions: List<String> = emptyList(),
    val multiFile: Boolean = false,
    // Extra metadata synced from RomM.
    val developer: String? = null,
    val publisher: String? = null,
    val franchise: String? = null,
    val players: String? = null,
    /** 0–100, as RomM reports it. */
    val rating: Float? = null,
    val ageRating: String? = null,
    val screenshots: List<String> = emptyList(),
    /** Lower-case hex hashes of the rom file(s), from RomM. */
    val hashes: List<String> = emptyList(),
    /** For a local game: the RomM game its info and artwork come from. */
    val matchedRommId: Int? = null,
    /** RetroAchievements game ID, when RomM knows it. */
    val raId: Int? = null,
) {
    val platform: Platform? get() = Platforms.byId(platformId)
    val hasRommInfo: Boolean get() = source == GameSource.ROMM || matchedRommId != null
}

@Serializable
data class RecentEntry(val game: Game, val lastPlayed: Long)

data class RommPlatform(
    val id: Int,
    val slug: String,
    val fsSlug: String,
    val name: String,
    val romCount: Int,
    val platform: Platform?,
)

sealed interface ConnectionState {
    data object NotConfigured : ConnectionState
    data object Checking : ConnectionState
    data class Connected(val version: String?, val user: String) : ConnectionState
    data class Failed(val message: String) : ConnectionState
}

/** A BIOS / firmware file stored in RomM for one system. */
@Serializable
data class RommFirmware(
    val id: Int,
    val rommPlatformId: Int,
    val fileName: String,
    val sizeBytes: Long = 0,
    val md5: String? = null,
    val verified: Boolean = false,
)
