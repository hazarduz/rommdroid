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
) {
    val platform: Platform? get() = Platforms.byId(platformId)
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
