package com.rommdroid.ra

import com.rommdroid.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class RaException(message: String) : IOException(message)

const val RA_MEDIA = "https://media.retroachievements.org"

@Serializable
data class RaProfile(
    val user: String,
    val avatarUrl: String,
    val points: Int,
    val softcorePoints: Int,
    val truePoints: Int,
    val memberSince: String? = null,
    val richPresence: String? = null,
)

/** A user's progress in one game, from the completion-progress list. */
@Serializable
data class RaProgress(
    val gameId: Int,
    val title: String,
    val total: Int,
    val earned: Int,
    val earnedHardcore: Int,
    /** "mastered", "completed", "beaten-hardcore", "beaten-softcore" or null. */
    val award: String? = null,
) {
    val best: Int get() = maxOf(earned, earnedHardcore)
    val isMastered: Boolean get() = award == "mastered" || award == "completed" || (total > 0 && best >= total)
}

@Serializable
data class RaAchievement(
    val id: Int,
    val title: String,
    val description: String,
    val points: Int,
    val badgeUrl: String,
    val lockedBadgeUrl: String,
    val earnedAt: String? = null,
    val earnedHardcoreAt: String? = null,
    val order: Int = 0,
    val type: String? = null,
    val unlockedBy: Int = 0,
) {
    val unlocked: Boolean get() = earnedAt != null || earnedHardcoreAt != null
}

@Serializable
data class RaGame(
    val id: Int,
    val title: String,
    val console: String,
    val iconUrl: String?,
    val players: Int,
    val achievements: List<RaAchievement>,
    val award: String? = null,
    val fetchedAt: Long = System.currentTimeMillis(),
) {
    val total: Int get() = achievements.size
    val earned: Int get() = achievements.count { it.unlocked }
    val earnedHardcore: Int get() = achievements.count { it.earnedHardcoreAt != null }
    val points: Int get() = achievements.sumOf { it.points }
    val earnedPoints: Int get() = achievements.filter { it.unlocked }.sumOf { it.points }
}

/**
 * RetroAchievements Web API (https://api-docs.retroachievements.org).
 * Authenticated with the user's own Web API key from retroachievements.org/settings.
 */
class RaClient(private val http: OkHttpClient, private val base: String = "https://retroachievements.org/API/") {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Login(val user: String, val key: String)

    private suspend fun get(endpoint: String, login: Login, vararg params: Pair<String, String>): JsonElement = withContext(Dispatchers.IO) {
        val url = (base + endpoint).toHttpUrl().newBuilder().apply {
            addQueryParameter("y", login.key)
            params.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        val req = Request.Builder().url(url).header("User-Agent", "RomMDroid/${BuildConfig.VERSION_NAME} (Android)").build()
        http.newCall(req).execute().use { resp ->
            if (resp.code == 401 || resp.code == 403) throw RaException("RetroAchievements rejected the username or Web API key.")
            if (resp.code == 429) throw RaException("RetroAchievements is rate-limiting requests; try again in a minute.")
            if (!resp.isSuccessful) throw RaException("RetroAchievements returned HTTP ${resp.code}.")
            val body = resp.body?.string().orEmpty()
            val el = runCatching { json.parseToJsonElement(body) }.getOrElse { throw RaException("Unexpected reply from RetroAchievements.") }
            // Errors come back as {"Error": "..."} or {"message": "..."} with HTTP 200 on some endpoints.
            (el as? JsonObject)?.let { o ->
                (o.str("Error") ?: o.str("error"))?.let { throw RaException(it) }
                if (o.size <= 2 && o.str("message") != null && o["User"] == null) throw RaException(o.str("message")!!)
            }
            el
        }
    }

    suspend fun profile(login: Login): RaProfile {
        val o = get("API_GetUserProfile.php", login, "u" to login.user) as? JsonObject ?: throw RaException("User not found.")
        val user = o.str("User") ?: throw RaException("User not found.")
        return RaProfile(
            user = user,
            avatarUrl = RA_MEDIA + (o.str("UserPic") ?: "/UserPic/$user.png"),
            points = o.int("TotalPoints") ?: 0,
            softcorePoints = o.int("TotalSoftcorePoints") ?: 0,
            truePoints = o.int("TotalTruePoints") ?: 0,
            memberSince = o.str("MemberSince"),
            richPresence = o.str("RichPresenceMsg")?.takeIf { it.isNotBlank() },
        )
    }

    /** Every game the user has progress in. */
    suspend fun completion(login: Login): List<RaProgress> {
        val out = mutableListOf<RaProgress>()
        var offset = 0
        while (true) {
            val o = get("API_GetUserCompletionProgress.php", login, "u" to login.user, "c" to "500", "o" to offset.toString()) as? JsonObject ?: break
            val results = (o["Results"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            results.forEach { r ->
                out += RaProgress(
                    gameId = r.int("GameID") ?: return@forEach,
                    title = r.str("Title").orEmpty(),
                    total = r.int("MaxPossible") ?: 0,
                    earned = r.int("NumAwarded") ?: 0,
                    earnedHardcore = r.int("NumAwardedHardcore") ?: 0,
                    award = r.str("HighestAwardKind"),
                )
            }
            offset += results.size
            val total = o.int("Total") ?: offset
            if (results.isEmpty() || offset >= total || offset >= 5000) break
        }
        return out
    }

    suspend fun game(login: Login, gameId: Int): RaGame {
        val o = get("API_GetGameInfoAndUserProgress.php", login, "u" to login.user, "g" to gameId.toString(), "a" to "1") as? JsonObject
            ?: throw RaException("Game not found on RetroAchievements.")
        val achievements = (o["Achievements"] as? JsonObject)?.values?.mapNotNull { it as? JsonObject }?.map { a ->
            val badge = a.str("BadgeName") ?: "00000"
            RaAchievement(
                id = a.int("ID") ?: 0,
                title = a.str("Title").orEmpty(),
                description = a.str("Description").orEmpty(),
                points = a.int("Points") ?: 0,
                badgeUrl = "$RA_MEDIA/Badge/$badge.png",
                lockedBadgeUrl = "$RA_MEDIA/Badge/${badge}_lock.png",
                earnedAt = a.str("DateEarned")?.takeIf { it.isNotBlank() },
                earnedHardcoreAt = a.str("DateEarnedHardcore")?.takeIf { it.isNotBlank() },
                order = a.int("DisplayOrder") ?: 0,
                type = a.str("type"),
                unlockedBy = a.int("NumAwarded") ?: 0,
            )
        }.orEmpty()
        return RaGame(
            id = o.int("ID") ?: gameId,
            title = o.str("Title").orEmpty(),
            console = o.str("ConsoleName").orEmpty(),
            iconUrl = o.str("ImageIcon")?.let { RA_MEDIA + it },
            players = o.int("NumDistinctPlayers") ?: 0,
            achievements = achievements,
            award = o.str("HighestAwardKind"),
        )
    }

    /** RetroAchievements hash (lower-case MD5) -> game ID, for one console. */
    suspend fun hashes(login: Login, consoleId: Int): Map<String, Int> {
        val arr = get("API_GetGameList.php", login, "i" to consoleId.toString(), "h" to "1", "f" to "1") as? JsonArray ?: return emptyMap()
        val map = HashMap<String, Int>()
        arr.mapNotNull { it as? JsonObject }.forEach { g ->
            val id = g.int("ID") ?: return@forEach
            (g["Hashes"] as? JsonArray)?.forEach { h -> (h as? JsonPrimitive)?.contentOrNull?.lowercase()?.let { map[it] = id } }
        }
        return map
    }
}

private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNull?.toDoubleOrNull()?.toInt() }
