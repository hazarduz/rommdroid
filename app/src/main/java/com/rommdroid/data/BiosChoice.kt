package com.rommdroid.data

import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * Lets a system or a single game use a BIOS of your choice with the built-in emulator.
 *
 * Emulator cores find their BIOS by fixed file names in the system folder (PCSX ReARMed tries
 * scph5501.bin, scph1001.bin…, mGBA reads gba_bios.bin). To make a core use the BIOS you picked,
 * the game is started with its own system folder: links to everything in the real one, minus the
 * other BIOS files for that system, plus the picked file under every name the core looks for.
 * Anything the core writes there is moved back into the real folder afterwards.
 */
object BiosChoice {
    const val AUTO = "auto"

    /** BIOS files of one system that stand in for each other (pick one), as the built-in core looks for them. */
    data class Rule(val names: List<String>, val sizes: Set<Long>, val pattern: Regex)

    val rules: Map<String, Rule> = mapOf(
        "psx" to Rule(listOf("scph5501.bin", "scph1001.bin", "scph7001.bin", "scph101.bin", "psxonpsp660.bin"), setOf(524288L),
            Regex("(?i).*(scph|psx|ps1|psone|playstation).*\\.bin")),
        "segacd" to Rule(listOf("bios_CD_U.bin", "bios_CD_E.bin", "bios_CD_J.bin"), setOf(131072L),
            Regex("(?i).*(bios_cd|mega.?cd|sega.?cd|us_scd|eu_mcd|jp_mcd).*\\.bin")),
        "gba" to Rule(listOf("gba_bios.bin"), setOf(16384L), Regex("(?i).*(gba|agb).*\\.bin")),
        "gb" to Rule(listOf("gb_bios.bin"), setOf(256L), Regex("(?i).*(gb_bios|dmg).*\\.bin")),
        "gbc" to Rule(listOf("gbc_bios.bin"), setOf(2304L, 2048L), Regex("(?i).*(gbc|cgb).*\\.bin")),
        "lynx" to Rule(listOf("lynxboot.img"), setOf(512L), Regex("(?i).*lynx.*\\.(img|bin)")),
    )

    fun supports(platform: Platform?) = platform != null && platform.id in rules

    fun platformKey(platformId: String) = "p:$platformId"
    fun gameKey(game: Game) = "g:${game.key}"

    /** What the game will use: its own pick, else the system's, else null (automatic). */
    fun effective(settings: SettingsState, game: Game): String? =
        (settings.biosChoices[gameKey(game)] ?: settings.biosChoices[platformKey(game.platformId)])?.takeIf { it != AUTO }

    /** A BIOS that can be picked for a system. */
    data class Option(val fileName: String, val installed: Boolean, val firmware: RommFirmware? = null)

    /**
     * BIOS files for [platform]: the ones in RomM for that system, plus files already in the system
     * folder that look like one (right size and name) and aren't RomM firmware of another system.
     */
    fun options(platform: Platform, systemDir: File, firmware: List<RommFirmware>, firmwarePlatform: (RommFirmware) -> String?, isInstalled: (RommFirmware) -> Boolean): List<Option> {
        val rule = rules[platform.id] ?: return emptyList()
        val mine = firmware.filter { firmwarePlatform(it) == platform.id }
        val others = firmware.filter { firmwarePlatform(it) != platform.id }.map { it.fileName }.toSet()
        val fromRomm = mine.map { Option(it.fileName, isInstalled(it), it) }
        val local = systemDir.listFiles().orEmpty()
            .filter { it.isFile && it.name !in others && mine.none { m -> m.fileName == it.name } }
            .filter { it.length() in rule.sizes && (rule.pattern.matches(it.name) || rule.names.any { n -> n.equals(it.name, true) }) }
            .map { Option(it.name, true) }
        return (fromRomm + local).sortedBy { it.fileName.lowercase() }
    }

    /**
     * Builds the system folder for one launch so the core sees only [chosen] (named as it expects).
     * [alternatives] are the other BIOS file names of the system, hidden for this launch.
     */
    fun stage(systemDir: File, runDir: File, platformId: String, chosen: File, alternatives: Collection<String>): File {
        val rule = rules.getValue(platformId)
        restore(runDir, systemDir)
        runDir.mkdirs()
        val hidden = (alternatives + rule.names).map { it.lowercase() }.toSet() + chosen.name.lowercase()
        val made = mutableListOf<String>()
        systemDir.listFiles().orEmpty().forEach { f ->
            if (f.name.lowercase() !in hidden && !f.name.endsWith(".part") && link(f, File(runDir, f.name))) made += f.name
        }
        (rule.names + chosen.name).distinct().forEach { if (link(chosen, File(runDir, it))) made += it }
        File(runDir, MANIFEST).writeText(made.joinToString("\n"))
        return runDir
    }

    /** Moves anything a core wrote into a launch folder back into the real system folder, then clears it. */
    fun restore(runDir: File, systemDir: File) {
        val manifest = File(runDir, MANIFEST)
        val ours = if (manifest.exists()) manifest.readLines().toSet() + MANIFEST else setOf(MANIFEST)
        runDir.listFiles().orEmpty().forEach { f ->
            // Never recurse into something we linked: that would delete the real files it points at.
            if (f.name in ours || isLink(f)) { f.delete(); return@forEach }
            val dest = File(systemDir, f.name)
            if (f.isDirectory) {
                f.walkBottomUp().filter { it.isFile }.forEach { src ->
                    val to = File(dest, src.relativeTo(f).path)
                    to.parentFile?.mkdirs()
                    if (!src.renameTo(to)) { src.copyTo(to, overwrite = true); src.delete() }
                }
                f.deleteRecursively()
            } else if (!f.renameTo(dest)) {
                f.copyTo(dest, overwrite = true); f.delete()
            }
        }
    }

    private const val MANIFEST = ".rommdroid-staged"

    /** Links [at] to [target]; copies a file where links aren't possible. True if something was made. */
    private fun link(target: File, at: File): Boolean =
        runCatching { symlink(target, at); at.exists() }.getOrDefault(false) ||
            (target.isFile && runCatching { target.copyTo(at, overwrite = true); true }.getOrDefault(false))

    private fun symlink(target: File, at: File) {
        if (android.os.Build.VERSION.SDK_INT >= 26) java.nio.file.Files.createSymbolicLink(at.toPath(), target.toPath())
        else Os.symlink(target.absolutePath, at.absolutePath)
    }

    private fun isLink(f: File): Boolean =
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 26) java.nio.file.Files.isSymbolicLink(f.toPath())
            else OsConstants.S_ISLNK(Os.lstat(f.absolutePath).st_mode)
        }.getOrDefault(false)
}
