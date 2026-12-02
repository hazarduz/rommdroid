package com.rommdroid.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import com.rommdroid.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** A published release that is newer than the running app. */
data class AppRelease(val version: String, val notes: String, val apkUrl: String, val sizeBytes: Long, val pageUrl: String)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val checkedAt: Long) : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    /** Waiting on the system installer (or the user's confirmation). */
    data class Installing(val release: AppRelease) : UpdateState
    /** RomMDroid isn't allowed to install apps yet; the user must allow it once. */
    data class NeedsPermission(val release: AppRelease) : UpdateState
    data class Failed(val message: String, val release: AppRelease?) : UpdateState
}

/**
 * Over-the-air updates from the GitHub Releases of [BuildConfig.UPDATE_REPO].
 *
 * A release counts when its tag is a version (v0.3.0) higher than the running app and it has an
 * .apk asset. The APK must be RomMDroid, signed with the same key, and have a higher versionCode;
 * Android refuses anything else. On Android 12+ later updates can install without a prompt once
 * RomMDroid has installed itself.
 */
class UpdateManager(private val context: Context, http: OkHttpClient) {
    private val http = http.newBuilder().readTimeout(2, TimeUnit.MINUTES).build()
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val currentVersion: String = BuildConfig.VERSION_NAME
    val repo: String = BuildConfig.UPDATE_REPO

    var autoCheck: Boolean
        get() = prefs.getBoolean("auto", true)
        set(v) { prefs.edit().putBoolean("auto", v).apply() }

    /** Release the user chose to skip on the home banner. */
    var dismissedVersion: String?
        get() = prefs.getString("dismissed", null)
        set(v) { prefs.edit().putString("dismissed", v).apply() }

    private var lastCheck: Long
        get() = prefs.getLong("last_check", 0)
        set(v) { prefs.edit().putLong("last_check", v).apply() }

    /** Called at start-up: at most every 6 hours, and only when automatic checks are on. */
    suspend fun checkIfDue() {
        if (!autoCheck || repo.isBlank()) return
        if (System.currentTimeMillis() - lastCheck < 6 * 3600_000L) return
        check()
    }

    suspend fun check() {
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.Installing) return
        _state.value = UpdateState.Checking
        _state.value = try {
            val release = latestRelease()
            lastCheck = System.currentTimeMillis()
            if (release != null && isNewer(release.version, currentVersion)) UpdateState.Available(release)
            else UpdateState.UpToDate(lastCheck)
        } catch (e: Exception) {
            UpdateState.Failed("Could not check for updates: ${e.message ?: e.javaClass.simpleName}", null)
        }
    }

    private suspend fun latestRelease(): AppRelease? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases?per_page=10")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "RomMDroid-updater")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("GitHub returned HTTP ${resp.code}")
            val arr = json.parseToJsonElement(resp.body?.string().orEmpty()) as? JsonArray ?: return@use null
            arr.mapNotNull { it as? JsonObject }
                .filter { (it["draft"] as? JsonPrimitive)?.booleanOrNull != true && (it["prerelease"] as? JsonPrimitive)?.booleanOrNull != true }
                .mapNotNull { r ->
                    val tag = (r["tag_name"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                    val asset = (r["assets"] as? JsonArray)?.mapNotNull { it as? JsonObject }
                        ?.firstOrNull { (it["name"] as? JsonPrimitive)?.contentOrNull?.endsWith(".apk", true) == true }
                        ?: return@mapNotNull null
                    AppRelease(
                        version = tag.removePrefix("v").removePrefix("V"),
                        notes = (r["body"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim(),
                        apkUrl = (asset["browser_download_url"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null,
                        sizeBytes = (asset["size"] as? JsonPrimitive)?.longOrNull ?: 0,
                        pageUrl = (r["html_url"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    )
                }
                .filter { parseVersion(it.version) != null }
                .maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
        }
    }

    fun canInstall(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Opens the system page where the user allows RomMDroid to install updates. */
    fun permissionIntent(): Intent =
        Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Downloads the release and hands it to the system installer. */
    suspend fun downloadAndInstall(release: AppRelease) {
        if (!canInstall()) { _state.value = UpdateState.NeedsPermission(release); return }
        try {
            val apk = download(release)
            verify(apk)
            _state.value = UpdateState.Installing(release)
            install(apk)
        } catch (e: Exception) {
            _state.value = UpdateState.Failed(e.message ?: "Update failed", release)
        }
    }

    private suspend fun download(release: AppRelease): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "RomMDroid-${release.version}.apk")
        _state.value = UpdateState.Downloading(release, 0f)
        val req = Request.Builder().url(release.apkUrl).header("User-Agent", "RomMDroid-updater").build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Download failed (HTTP ${resp.code})")
            val body = resp.body ?: throw IllegalStateException("Empty download")
            val total = body.contentLength().takeIf { it > 0 } ?: release.sizeBytes
            body.byteStream().use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(128 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        read += n
                        if (total > 0) _state.value = UpdateState.Downloading(release, (read.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
        target
    }

    /** Refuses anything that isn't a newer build of this app. */
    private fun verify(apk: File) {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageArchiveInfo(apk.absolutePath, 0)
            ?: throw IllegalStateException("The downloaded file is not a valid APK")
        if (info.packageName != context.packageName) throw IllegalStateException("The update is for a different app (${info.packageName})")
        val current = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        val newCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        @Suppress("DEPRECATION")
        val curCode = if (Build.VERSION.SDK_INT >= 28) current.longVersionCode else current.versionCode.toLong()
        if (newCode <= curCode) throw IllegalStateException("The release is not newer than the installed app")
    }

    private suspend fun install(apk: File) = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("RomMDroid.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(context, id, intent, flags)
            session.commit(pending.intentSender)
        }
    }

    /** Called by [InstallResultReceiver]. Success restarts the app, so only failures land here. */
    internal fun onInstallResult(status: Int, message: String?) {
        val release = (_state.value as? UpdateState.Installing)?.release
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> _state.value = UpdateState.UpToDate(System.currentTimeMillis())
            PackageInstaller.STATUS_FAILURE_ABORTED -> _state.value = release?.let { UpdateState.Available(it) } ?: UpdateState.Idle
            else -> _state.value = UpdateState.Failed(installError(status, message), release)
        }
    }

    private fun installError(status: Int, message: String?): String = when (status) {
        PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
            "Android refused the update because it is signed with a different key. Uninstall RomMDroid and install the new APK by hand."
        PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough storage space to install the update."
        PackageInstaller.STATUS_FAILURE_BLOCKED -> "The update was blocked by the device."
        else -> "The update could not be installed" + (message?.let { ": $it" } ?: ".")
    }

    fun clearStatus() {
        if (_state.value is UpdateState.Failed || _state.value is UpdateState.NeedsPermission) _state.value = UpdateState.Idle
    }

    companion object {
        fun parseVersion(v: String): List<Int>? {
            val core = v.trim().removePrefix("v").substringBefore('-').substringBefore('+')
            val parts = core.split('.')
            if (parts.isEmpty() || parts.size > 4) return null
            return parts.map { it.toIntOrNull() ?: return null }
        }

        fun compareVersions(a: String, b: String): Int {
            val x = parseVersion(a) ?: return -1
            val y = parseVersion(b) ?: return 1
            for (i in 0 until maxOf(x.size, y.size)) {
                val c = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
                if (c != 0) return c
            }
            return 0
        }

        fun isNewer(candidate: String, current: String) = compareVersions(candidate, current) > 0
    }
}

