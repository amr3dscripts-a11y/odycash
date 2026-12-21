package com.odycash.app

import com.odycash.app.core.Updater
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class UpdaterTest {

    private val json = """
        {
          "odycash": {"versionCode": 38, "versionName": "1.9.3", "url": "https://x/v.apk", "sha256": "aa", "size": 123, "notes": "fix"}
        }
    """.trimIndent()

    @Test fun parseManifest_readsApp() {
        val v = Updater.parseManifest(json, "odycash")!!
        assertEquals(38, v.versionCode)
        assertEquals("1.9.3", v.versionName)
        assertEquals("https://x/v.apk", v.url)
        assertEquals(123L, v.size)
    }

    @Test fun parseManifest_missingSection_returnsNull() {
        assertNull(Updater.parseManifest("""{"other": {"versionCode": 9}}""", "odycash"))
    }

    @Test fun parseManifest_badJson_returnsNull() {
        assertNull(Updater.parseManifest("not json", "odycash"))
    }

    @Test fun isNewer_comparesVersionCodes() {
        val info = Updater.Info(38, "1.9.3", "u", "s", 1, "")
        assertTrue(Updater.isNewer(info, 37))
        assertFalse(Updater.isNewer(info, 38))
        assertFalse(Updater.isNewer(info, 39))
    }

    @Test fun sha256Hex_hashesKnownBytes() {
        val f = File.createTempFile("upd", ".bin")
        f.writeBytes("abc".toByteArray())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Updater.sha256Hex(f))
        f.delete()
    }
}
