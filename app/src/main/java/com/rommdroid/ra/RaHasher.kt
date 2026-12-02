package com.rommdroid.ra

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Computes RetroAchievements' identifying hash for a ROM, following
 * https://docs.retroachievements.org/developer-docs/game-identification.html
 *
 * Supported: whole-file MD5 systems, the header rules for NES, FDS, SNES, PC Engine and Lynx,
 * N64 byte orders, and the Nintendo DS method. Disc systems (PlayStation, Mega-CD) are left to
 * the RetroAchievements ID that RomM provides.
 */
object RaHasher {
    /** RomMDroid platform id -> RetroAchievements console id. */
    val consoles = mapOf(
        "md" to 1, "n64" to 2, "snes" to 3, "gb" to 4, "gba" to 5, "gbc" to 6, "nes" to 7, "pce" to 8,
        "segacd" to 9, "32x" to 10, "sms" to 11, "psx" to 12, "lynx" to 13, "ngp" to 14, "gg" to 15,
        "nds" to 18, "a2600" to 25, "ws" to 53, "3ds" to 62,
    )
    private val hashable = setOf("md", "n64", "snes", "gb", "gba", "gbc", "nes", "pce", "32x", "sms", "lynx", "ngp", "gg", "nds", "a2600", "ws")
    private const val MAX_BYTES = 128L * 1024 * 1024

    fun supports(platformId: String) = platformId in hashable

    /** Hash of a ROM in a local folder (or inside a single-game .zip there). */
    fun hash(context: Context, uri: Uri, fileName: String, platformId: String, size: Long): String? {
        if (!supports(platformId)) return null
        if (fileName.endsWith(".zip", true)) {
            return context.contentResolver.openInputStream(uri)?.use { zipped(it, platformId) }
        }
        if (size > MAX_BYTES && platformId != "nds") return null
        val bytes = context.contentResolver.openInputStream(uri)?.use { read(it, MAX_BYTES) } ?: return null
        return hashBytes(bytes, platformId)
    }

    private fun zipped(input: InputStream, platformId: String): String? {
        ZipInputStream(input.buffered()).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                if (!e.isDirectory && !e.name.endsWith(".txt", true) && !e.name.endsWith(".nfo", true)) {
                    return hashBytes(read(zip, MAX_BYTES) ?: return null, platformId)
                }
                e = zip.nextEntry
            }
        }
        return null
    }

    private fun read(input: InputStream, max: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(256 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > max) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    fun hashBytes(b: ByteArray, platformId: String): String? = when (platformId) {
        "nes" -> md5(b, if (startsWith(b, "NES\u001a") || startsWith(b, "FDS\u001a")) 16 else 0)
        "snes" -> md5(b, if (b.size % 8192 == 512) 512 else 0)
        "pce" -> md5(b, if (b.size % (128 * 1024) == 512) 512 else 0)
        "lynx" -> md5(b, if (startsWith(b, "LYNX\u0000")) 64 else 0)
        "n64" -> md5(n64BigEndian(b), 0)
        "nds" -> nds(b)
        else -> md5(b, 0)
    }

    private fun startsWith(b: ByteArray, s: String) = b.size >= s.length && s.indices.all { b[it] == s[it].code.toByte() }

    /** .v64 (byte-swapped) and .n64 (little-endian) are hashed as their .z64 (big-endian) form. */
    private fun n64BigEndian(b: ByteArray): ByteArray {
        if (b.size < 4) return b
        val first = b[0].toInt() and 0xFF
        return when (first) {
            0x80 -> b // already big-endian
            0x37 -> ByteArray(b.size).also { o -> var i = 0; while (i + 1 < b.size) { o[i] = b[i + 1]; o[i + 1] = b[i]; i += 2 } }
            0x40 -> ByteArray(b.size).also { o -> var i = 0; while (i + 3 < b.size) { o[i] = b[i + 3]; o[i + 1] = b[i + 2]; o[i + 2] = b[i + 1]; o[i + 3] = b[i]; i += 4 } }
            else -> b
        }
    }

    /** Header (0x160) + ARM9 code + ARM7 code + icon/title block (0xA00). */
    private fun nds(b: ByteArray): String? {
        if (b.size < 0x160) return null
        fun u32(at: Int) = (b[at].toLong() and 0xFF) or ((b[at + 1].toLong() and 0xFF) shl 8) or
            ((b[at + 2].toLong() and 0xFF) shl 16) or ((b[at + 3].toLong() and 0xFF) shl 24)
        val arm9Addr = u32(0x20); val arm9Size = u32(0x2C)
        val arm7Addr = u32(0x30); val arm7Size = u32(0x3C)
        val iconAddr = u32(0x68)
        if (arm9Size + arm7Size > 16L * 1024 * 1024) return null
        val md = MessageDigest.getInstance("MD5")
        md.update(b, 0, 0x160)
        fun part(addr: Long, len: Long) {
            if (addr < 0 || addr >= b.size) return
            val end = minOf(b.size.toLong(), addr + len).toInt()
            md.update(b, addr.toInt(), end - addr.toInt())
            if (addr + len > b.size) md.update(ByteArray((addr + len - b.size).toInt()))
        }
        part(arm9Addr, arm9Size)
        part(arm7Addr, arm7Size)
        if (iconAddr != 0L) part(iconAddr, 0xA00) else md.update(ByteArray(0xA00))
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun md5(b: ByteArray, skip: Int): String {
        val md = MessageDigest.getInstance("MD5")
        md.update(b, skip, b.size - skip)
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
