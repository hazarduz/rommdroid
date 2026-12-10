package com.rommdroid.data

/** How the platform's hardware looks; drives the generated artwork in the launcher. */
enum class FormFactor { CONSOLE, HANDHELD_TALL, HANDHELD_WIDE, DUAL_SCREEN, DISC_CONSOLE }

/** Which on-screen controller layout a platform uses. */
enum class PadStyle { SMS, MEGADRIVE, NES, SNES, GAMEBOY, GBA, NDS, N3DS, PSX, N64, GENERIC }

/** Cartridge-ish shape used for generated box art when a game has no cover. */
enum class MediaStyle { CART_GB, CART_GBA, CART_SMS, CART_MD, CART_NES, CARD_DS, DISC }

@kotlinx.serialization.Serializable
data class Platform(
    val id: String,
    val name: String,
    val shortName: String,
    val maker: String,
    val year: Int,
    /** libretro core name without the `_libretro_android.so` suffix; null = external emulator only. */
    val core: String?,
    val extensions: Set<String>,
    /** RomM / IGDB slugs and folder names that map to this platform. */
    val aliases: Set<String>,
    val primary: Long,
    val secondary: Long,
    val accent: Long,
    val formFactor: FormFactor,
    val pad: PadStyle,
    val media: MediaStyle,
    val bits: String,
    /** Cores that are known to be heavy or need extra setup. */
    val coreNote: String? = null,
    /** Default: run inside RomMDroid (true) or hand off to another emulator app (false). */
    val builtInByDefault: Boolean = core != null,
    /** Added at run time for a system RomM has that RomMDroid has no built-in entry for. */
    val fromRomm: Boolean = false,
)

object Platforms {
    private val builtIn: List<Platform> = listOf(
        Platform(
            id = "sms", name = "Master System", shortName = "SMS", maker = "Sega", year = 1986,
            core = "genesis_plus_gx", extensions = setOf("sms"),
            aliases = setOf("sms", "mastersystem", "master-system", "sega-master-system", "segams"),
            primary = 0xFF1A1A1E, secondary = 0xFF2B2B31, accent = 0xFFE60012,
            formFactor = FormFactor.CONSOLE, pad = PadStyle.SMS, media = MediaStyle.CART_SMS, bits = "8-BIT",
        ),
        Platform(
            id = "gg", name = "Game Gear", shortName = "GG", maker = "Sega", year = 1990,
            core = "genesis_plus_gx", extensions = setOf("gg"),
            aliases = setOf("gamegear", "gg", "game-gear", "sega-game-gear"),
            primary = 0xFF202024, secondary = 0xFF34343A, accent = 0xFF1E6BFF,
            formFactor = FormFactor.HANDHELD_WIDE, pad = PadStyle.SMS, media = MediaStyle.CART_SMS, bits = "8-BIT",
        ),
        Platform(
            id = "md", name = "Mega Drive", shortName = "MD", maker = "Sega", year = 1988,
            core = "genesis_plus_gx", extensions = setOf("md", "gen", "smd", "68k", "sgd"),
            aliases = setOf("genesis-slash-megadrive", "genesis", "megadrive", "mega-drive", "md", "sega-genesis", "sega-mega-drive"),
            primary = 0xFF0E0E10, secondary = 0xFF26262B, accent = 0xFFD4AF37,
            formFactor = FormFactor.CONSOLE, pad = PadStyle.MEGADRIVE, media = MediaStyle.CART_MD, bits = "16-BIT",
        ),
        Platform(
            id = "segacd", name = "Mega-CD", shortName = "MCD", maker = "Sega", year = 1991,
            core = "genesis_plus_gx", extensions = setOf(),
            aliases = setOf("segacd", "sega-cd", "megacd", "mega-cd", "sega-mega-cd"),
            primary = 0xFF15151A, secondary = 0xFF2C2C33, accent = 0xFF29B6F6,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.MEGADRIVE, media = MediaStyle.DISC, bits = "16-BIT",
            coreNote = "Needs Mega-CD BIOS files (bios_CD_U.bin / _E / _J) in the BIOS folder.",
        ),
        Platform(
            id = "32x", name = "32X", shortName = "32X", maker = "Sega", year = 1994,
            core = "picodrive", extensions = setOf("32x"),
            aliases = setOf("sega32", "32x", "sega-32x", "sega32x"),
            primary = 0xFF141416, secondary = 0xFF2A2A2F, accent = 0xFFFFC400,
            formFactor = FormFactor.CONSOLE, pad = PadStyle.MEGADRIVE, media = MediaStyle.CART_MD, bits = "32-BIT",
        ),
        Platform(
            id = "nes", name = "NES", shortName = "NES", maker = "Nintendo", year = 1985,
            core = "fceumm", extensions = setOf("nes", "fds", "unf", "unif"),
            aliases = setOf("nes", "famicom", "fds", "nintendo-entertainment-system"),
            primary = 0xFF8C8C8C, secondary = 0xFFBDBDBD, accent = 0xFFD32F2F,
            formFactor = FormFactor.CONSOLE, pad = PadStyle.NES, media = MediaStyle.CART_NES, bits = "8-BIT",
        ),
        Platform(
            id = "snes", name = "Super Nintendo", shortName = "SNES", maker = "Nintendo", year = 1990,
            core = "snes9x", extensions = setOf("sfc", "smc", "swc", "fig", "bs"),
            aliases = setOf("snes", "sfam", "super-nintendo", "superfamicom", "super-famicom"),
            primary = 0xFF9E9AB8, secondary = 0xFFCFCBE3, accent = 0xFF5E35B1,
            formFactor = FormFactor.CONSOLE, pad = PadStyle.SNES, media = MediaStyle.CART_NES, bits = "16-BIT",
        ),
        Platform(
            id = "n64", name = "Nintendo 64", shortName = "N64", maker = "Nintendo", year = 1996,
            core = "mupen64plus_next_gles3", extensions = setOf("n64", "z64", "v64"),
            aliases = setOf("n64", "nintendo-64", "nintendo64"),
            primary = 0xFF2B2B2B, secondary = 0xFF424242, accent = 0xFF2E7D32,
            formFactor = FormFactor.CONSOLE, pad = PadStyle.N64, media = MediaStyle.CART_NES, bits = "64-BIT",
            coreNote = "Demanding: best on recent devices.",
        ),
        Platform(
            id = "gb", name = "Game Boy", shortName = "GB", maker = "Nintendo", year = 1989,
            core = "gambatte", extensions = setOf("gb", "dmg"),
            aliases = setOf("gb", "gameboy", "game-boy"),
            primary = 0xFFC4C2B6, secondary = 0xFFDAD8CC, accent = 0xFF8BAC0F,
            formFactor = FormFactor.HANDHELD_TALL, pad = PadStyle.GAMEBOY, media = MediaStyle.CART_GB, bits = "8-BIT",
        ),
        Platform(
            id = "gbc", name = "Game Boy Color", shortName = "GBC", maker = "Nintendo", year = 1998,
            core = "gambatte", extensions = setOf("gbc", "cgb", "sgb"),
            aliases = setOf("gbc", "gameboy-color", "game-boy-color"),
            primary = 0xFF5B2A86, secondary = 0xFF7B3FB0, accent = 0xFFFFD23F,
            formFactor = FormFactor.HANDHELD_TALL, pad = PadStyle.GAMEBOY, media = MediaStyle.CART_GB, bits = "8-BIT",
        ),
        Platform(
            id = "gba", name = "Game Boy Advance", shortName = "GBA", maker = "Nintendo", year = 2001,
            core = "mgba", extensions = setOf("gba", "agb"),
            aliases = setOf("gba", "gameboy-advance", "game-boy-advance"),
            primary = 0xFF3D2E8F, secondary = 0xFF5545B5, accent = 0xFF9FA8FF,
            formFactor = FormFactor.HANDHELD_WIDE, pad = PadStyle.GBA, media = MediaStyle.CART_GBA, bits = "32-BIT",
        ),
        Platform(
            id = "nds", name = "Nintendo DS", shortName = "NDS", maker = "Nintendo", year = 2004,
            core = "melonds", extensions = setOf("nds", "dsi"),
            aliases = setOf("nds", "nintendo-ds", "ds"),
            primary = 0xFF3A3F47, secondary = 0xFF59606B, accent = 0xFFC0C6CF,
            formFactor = FormFactor.DUAL_SCREEN, pad = PadStyle.NDS, media = MediaStyle.CARD_DS, bits = "DUAL",
            coreNote = "Tap the lower screen to use the touch screen.",
        ),
        Platform(
            id = "3ds", name = "Nintendo 3DS", shortName = "3DS", maker = "Nintendo", year = 2011,
            core = "citra", extensions = setOf("3ds", "cci", "cxi", "3dsx", "app"),
            aliases = setOf("3ds", "nintendo-3ds", "n3ds", "new-nintendo-3ds"),
            primary = 0xFF0B4F6C, secondary = 0xFF13739B, accent = 0xFFE53935,
            formFactor = FormFactor.DUAL_SCREEN, pad = PadStyle.N3DS, media = MediaStyle.CARD_DS, bits = "3D",
            coreNote = "Runs in RomMDroid with the Citra core (needs OpenGL ES 3.2; best on recent devices such as Snapdragon 8-series). " +
                "Games must be decrypted (.3ds/.cci/.cxi/.3dsx). You can still pick another emulator app in Settings → Emulators.",
        ),
        Platform(
            id = "psx", name = "PlayStation", shortName = "PS1", maker = "Sony", year = 1994,
            core = "pcsx_rearmed", extensions = setOf("pbp", "m3u", "cbn", "psexe"),
            aliases = setOf("ps", "psx", "ps1", "playstation", "sony-playstation", "playstation-1"),
            primary = 0xFFB8B8B8, secondary = 0xFFD6D6D6, accent = 0xFF3B5BA5,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.PSX, media = MediaStyle.DISC, bits = "32-BIT",
            coreNote = "Works without BIOS; add scph5501.bin to the BIOS folder for best compatibility.",
        ),
        Platform(
            id = "pce", name = "PC Engine", shortName = "PCE", maker = "NEC", year = 1987,
            core = "mednafen_pce_fast", extensions = setOf("pce", "sgx"),
            aliases = setOf("turbografx16--1", "pce", "pcengine", "tg16", "turbografx-16", "turbografx16"),
            primary = 0xFFEDEDED, secondary = 0xFFFFFFFF, accent = 0xFFFF6F00,
            formFactor = FormFactor.CONSOLE, pad = PadStyle.NES, media = MediaStyle.CART_SMS, bits = "8-BIT",
        ),
        Platform(
            id = "ngp", name = "Neo Geo Pocket", shortName = "NGP", maker = "SNK", year = 1998,
            core = "mednafen_ngp", extensions = setOf("ngp", "ngc", "ngpc"),
            aliases = setOf("neo-geo-pocket", "ngp", "neo-geo-pocket-color", "ngpc"),
            primary = 0xFF1C2A5A, secondary = 0xFF2E4384, accent = 0xFFFFD54F,
            formFactor = FormFactor.HANDHELD_WIDE, pad = PadStyle.SMS, media = MediaStyle.CART_SMS, bits = "16-BIT",
        ),
        Platform(
            id = "ws", name = "WonderSwan", shortName = "WS", maker = "Bandai", year = 1999,
            core = "mednafen_wswan", extensions = setOf("ws", "wsc"),
            aliases = setOf("wonderswan", "ws", "wonderswan-color", "wsc"),
            primary = 0xFF2F6F5E, secondary = 0xFF3F907A, accent = 0xFFFFEB3B,
            formFactor = FormFactor.HANDHELD_WIDE, pad = PadStyle.SMS, media = MediaStyle.CART_SMS, bits = "16-BIT",
        ),
        Platform(
            id = "lynx", name = "Lynx", shortName = "LYNX", maker = "Atari", year = 1989,
            core = "handy", extensions = setOf("lnx"),
            aliases = setOf("lynx", "atari-lynx"),
            primary = 0xFF262626, secondary = 0xFF3A3A3A, accent = 0xFFFF7043,
            formFactor = FormFactor.HANDHELD_WIDE, pad = PadStyle.SMS, media = MediaStyle.CART_SMS, bits = "16-BIT",
        ),
        Platform(
            id = "a2600", name = "Atari 2600", shortName = "2600", maker = "Atari", year = 1977,
            core = "stella2014", extensions = setOf("a26"),
            aliases = setOf("atari2600", "atari-2600", "a2600", "2600"),
            primary = 0xFF3E2723, secondary = 0xFF5D4037, accent = 0xFFFF9800,
            formFactor = FormFactor.CONSOLE, pad = PadStyle.SMS, media = MediaStyle.CART_SMS, bits = "8-BIT",
        ),
        // Systems played in a separate emulator app (no Android core for RomMDroid's engine).
        Platform(
            id = "gc", name = "GameCube", shortName = "GC", maker = "Nintendo", year = 2001,
            core = null, extensions = setOf("gcm", "gcz", "rvz", "wia", "tgc", "dol"),
            aliases = setOf("ngc", "gc", "gamecube", "nintendo-gamecube", "gcn"),
            primary = 0xFF3F2F7A, secondary = 0xFF5A47A8, accent = 0xFFB8A9F0,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.GENERIC, media = MediaStyle.DISC, bits = "128-BIT",
            coreNote = "Opens in Dolphin.",
        ),
        Platform(
            id = "wii", name = "Wii", shortName = "WII", maker = "Nintendo", year = 2006,
            core = null, extensions = setOf("wbfs", "wad"),
            aliases = setOf("wii", "nintendo-wii"),
            primary = 0xFFB9BEC6, secondary = 0xFFDDE1E6, accent = 0xFF34B4E4,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.GENERIC, media = MediaStyle.DISC, bits = "WII",
            coreNote = "Opens in Dolphin.",
        ),
        Platform(
            id = "wiiu", name = "Wii U", shortName = "WIIU", maker = "Nintendo", year = 2012,
            core = null, extensions = setOf("wua", "wud", "wux", "rpx", "wuhb"),
            aliases = setOf("wiiu", "wii-u", "nintendo-wii-u"),
            primary = 0xFF1A1C22, secondary = 0xFF33363F, accent = 0xFF00A6D6,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.GENERIC, media = MediaStyle.DISC, bits = "HD",
            coreNote = "Opens in Cemu.",
        ),
        Platform(
            id = "switch", name = "Switch", shortName = "NSW", maker = "Nintendo", year = 2017,
            core = null, extensions = setOf("nsp", "xci", "nro", "nca", "nso"),
            aliases = setOf("switch", "nintendo-switch", "nsw"),
            primary = 0xFF2B2B30, secondary = 0xFF45454D, accent = 0xFFE60012,
            formFactor = FormFactor.HANDHELD_WIDE, pad = PadStyle.GENERIC, media = MediaStyle.CARD_DS, bits = "HYBRID",
            coreNote = "Opens in a Switch emulator app (e.g. Kenji-NX or Eden).",
        ),
        Platform(
            id = "ps2", name = "PlayStation 2", shortName = "PS2", maker = "Sony", year = 2000,
            core = null, extensions = setOf(),
            aliases = setOf("ps2", "playstation-2", "playstation2", "sony-playstation-2"),
            primary = 0xFF15171C, secondary = 0xFF2A2E38, accent = 0xFF2F5BD3,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.PSX, media = MediaStyle.DISC, bits = "128-BIT",
            coreNote = "Opens in NetherSX2 / AetherSX2.",
        ),
        Platform(
            id = "ps3", name = "PlayStation 3", shortName = "PS3", maker = "Sony", year = 2006,
            core = null, extensions = setOf("ps3"),
            aliases = setOf("ps3", "playstation-3", "playstation3", "sony-playstation-3"),
            primary = 0xFF0C0C0E, secondary = 0xFF24252B, accent = 0xFFC0C4CC,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.PSX, media = MediaStyle.DISC, bits = "HD",
            coreNote = "Opens in aPS3e (ISO games).",
        ),
        Platform(
            id = "psp", name = "PlayStation Portable", shortName = "PSP", maker = "Sony", year = 2004,
            core = null, extensions = setOf("cso"),
            aliases = setOf("psp", "playstation-portable", "sony-psp"),
            primary = 0xFF17181C, secondary = 0xFF2C2E36, accent = 0xFF8A93A6,
            formFactor = FormFactor.HANDHELD_WIDE, pad = PadStyle.PSX, media = MediaStyle.DISC, bits = "32-BIT",
            coreNote = "Opens in PPSSPP.",
        ),
        Platform(
            id = "psvita", name = "PS Vita", shortName = "VITA", maker = "Sony", year = 2011,
            core = null, extensions = setOf("psvita", "vpk"),
            aliases = setOf("psvita", "ps-vita", "vita", "playstation-vita"),
            primary = 0xFF101318, secondary = 0xFF262B34, accent = 0xFF3B7BEA,
            formFactor = FormFactor.HANDHELD_WIDE, pad = PadStyle.PSX, media = MediaStyle.CARD_DS, bits = "HD",
            coreNote = "Opens in Vita3K.",
        ),
        Platform(
            id = "dc", name = "Dreamcast", shortName = "DC", maker = "Sega", year = 1998,
            core = null, extensions = setOf("cdi", "gdi"),
            aliases = setOf("dc", "dreamcast", "sega-dreamcast"),
            primary = 0xFFE6E6E8, secondary = 0xFFF7F7F8, accent = 0xFFE8561E,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.GENERIC, media = MediaStyle.DISC, bits = "128-BIT",
            coreNote = "Opens in Flycast or Redream.",
        ),
        Platform(
            id = "saturn", name = "Saturn", shortName = "SAT", maker = "Sega", year = 1994,
            core = null, extensions = setOf(),
            aliases = setOf("saturn", "sega-saturn", "segasaturn"),
            primary = 0xFF1B1B20, secondary = 0xFF34343C, accent = 0xFF3E6FD8,
            formFactor = FormFactor.DISC_CONSOLE, pad = PadStyle.MEGADRIVE, media = MediaStyle.DISC, bits = "32-BIT",
            coreNote = "Opens in Yaba Sanshiro 2.",
        ),
    )

    /** Systems added from RomM at run time (anything RomMDroid has no entry for). */
    @Volatile private var extra: List<Platform> = emptyList()

    /** Every system: the built-in ones, then any added from RomM. */
    val all: List<Platform> get() = builtIn + extra

    @Volatile private var byId: Map<String, Platform> = emptyMap()
    @Volatile private var byAlias: Map<String, Platform> = emptyMap()
    @Volatile private var byExt: Map<String, Platform> = emptyMap()

    init { reindex() }

    private fun reindex() {
        val list = all
        byId = list.associateBy { it.id }
        byAlias = buildMap { list.forEach { p -> p.aliases.forEach { put(it.lowercase(), p) }; put(p.id, p) } }
        byExt = buildMap { builtIn.forEach { p -> p.extensions.forEach { putIfAbsent(it, p) } } }
    }

    /** Adds (or replaces) systems that came from RomM. */
    @Synchronized
    fun register(fromRomm: List<Platform>) {
        val known = builtIn.map { it.id }.toSet()
        extra = (extra.filter { e -> fromRomm.none { it.id == e.id } } + fromRomm.filter { it.id !in known }).sortedBy { it.name.lowercase() }
        reindex()
    }

    val rommOnly: List<Platform> get() = extra

    /** Extensions shared by several disc systems; resolved through the folder name. */
    val discExtensions = setOf("cue", "bin", "chd", "iso", "img", "ccd", "mdf", "mds", "toc", "ecm")

    fun byId(id: String): Platform? = byId[id]
    fun byAlias(slug: String?): Platform? = slug?.lowercase()?.let { byAlias[it] }
    fun byExtension(ext: String): Platform? = byExt[ext.lowercase()]

    /** Systems shown first on the home screen (the ones the launcher is built around). */
    val featured = listOf("sms", "md", "gb", "gbc", "gba", "nds", "3ds", "psx")
}
