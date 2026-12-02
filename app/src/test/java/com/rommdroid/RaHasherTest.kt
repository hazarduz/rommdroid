package com.rommdroid

import com.rommdroid.ra.RaHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.security.MessageDigest

class RaHasherTest {
    private fun md5(b: ByteArray) = MessageDigest.getInstance("MD5").digest(b).joinToString("") { "%02x".format(it) }
    private fun rom(n: Int) = ByteArray(n) { (it * 31 + 7).toByte() }

    @Test fun plainSystemsHashTheWholeFile() {
        val b = rom(32768)
        for (p in listOf("gb", "gbc", "gba", "md", "sms", "gg", "a2600", "ngp", "ws", "32x")) assertEquals(p, md5(b), RaHasher.hashBytes(b, p))
    }

    @Test fun nesSkipsTheInesHeader() {
        val body = rom(40960)
        val withHeader = "NES\u001a".toByteArray(Charsets.ISO_8859_1) + ByteArray(12) + body
        assertEquals(md5(body), RaHasher.hashBytes(withHeader, "nes"))
        assertEquals(md5(body), RaHasher.hashBytes(body, "nes"))
    }

    @Test fun snesSkipsCopierHeaderOnlyWhenPresent() {
        val body = rom(8192 * 64)
        assertEquals(md5(body), RaHasher.hashBytes(ByteArray(512) + body, "snes"))
        assertEquals(md5(body), RaHasher.hashBytes(body, "snes"))
    }

    @Test fun pcEngineAndLynxHeaders() {
        val pce = rom(128 * 1024 * 2)
        assertEquals(md5(pce), RaHasher.hashBytes(ByteArray(512) + pce, "pce"))
        val lynx = rom(65536)
        assertEquals(md5(lynx), RaHasher.hashBytes("LYNX\u0000".toByteArray(Charsets.ISO_8859_1) + ByteArray(59) + lynx, "lynx"))
    }

    @Test fun n64ByteOrdersHashAlike() {
        val z64 = rom(4096).also { it[0] = 0x80.toByte(); it[1] = 0x37; it[2] = 0x12; it[3] = 0x40 }
        val v64 = ByteArray(z64.size).also { o -> for (i in z64.indices step 2) { o[i] = z64[i + 1]; o[i + 1] = z64[i] } }
        val n64 = ByteArray(z64.size).also { o -> for (i in z64.indices step 4) { o[i] = z64[i + 3]; o[i + 1] = z64[i + 2]; o[i + 2] = z64[i + 1]; o[i + 3] = z64[i] } }
        val want = md5(z64)
        assertEquals(want, RaHasher.hashBytes(z64, "n64"))
        assertEquals(want, RaHasher.hashBytes(v64, "n64"))
        assertEquals(want, RaHasher.hashBytes(n64, "n64"))
    }

    @Test fun ndsHashesHeaderBootCodeAndIcon() {
        val b = rom(0x10000)
        fun put(at: Int, v: Int) { for (i in 0..3) b[at + i] = (v shr (8 * i)).toByte() }
        put(0x20, 0x4000); put(0x2C, 0x1000)   // arm9 at 0x4000, 0x1000 bytes
        put(0x30, 0x8000); put(0x3C, 0x800)    // arm7 at 0x8000, 0x800 bytes
        put(0x68, 0xA000)                      // icon/title at 0xA000
        val expected = md5(b.copyOfRange(0, 0x160) + b.copyOfRange(0x4000, 0x5000) + b.copyOfRange(0x8000, 0x8800) + b.copyOfRange(0xA000, 0xAA00))
        assertEquals(expected, RaHasher.hashBytes(b, "nds"))
        b[0x9000] = 1 // bytes outside those regions don't matter
        assertEquals(expected, RaHasher.hashBytes(b, "nds"))
        b[0x4001] = (b[0x4001] + 1).toByte()
        assertNotEquals(expected, RaHasher.hashBytes(b, "nds"))
    }

    @Test fun discSystemsAreLeftToRomm() {
        assertEquals(false, RaHasher.supports("psx"))
        assertEquals(false, RaHasher.supports("segacd"))
        assertEquals(true, RaHasher.supports("nds"))
    }
}
