package com.lexi.akis

import com.lexi.akis.data.Quality
import com.lexi.akis.data.Settings
import com.lexi.akis.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AkisTest {
    private fun release(tag: String, apk: Boolean = true, draft: Boolean = false) = """
        {"tag_name":"$tag","name":"Akış 0.1.7","body":"- Yeni ayarlar\n- Düzeltmeler","draft":$draft,"prerelease":false,
         "assets":[${if (apk) """{"name":"akis-7.apk","browser_download_url":"https://github.com/x/akis-7.apk","size":1234}""" else ""}]}
    """.trimIndent()

    @Test fun yeniSurumBulunur() {
        val i = Updater.parseRelease(release("build-7"), installedCode = 5)!!
        assertEquals(7, i.code); assertEquals("0.1.7", i.name); assertEquals(1234L, i.size)
        assertTrue(i.notes.startsWith("- Yeni ayarlar"))
    }

    @Test fun eskiVeyaEksikSurumAtlanir() {
        assertNull(Updater.parseRelease(release("build-7"), installedCode = 7))
        assertNull(Updater.parseRelease(release("build-9", apk = false), installedCode = 1))
        assertNull(Updater.parseRelease(release("build-9", draft = true), installedCode = 1))
        assertNull(Updater.parseRelease(release("v1.0"), installedCode = 1))
    }

    @Test fun bitHiziVeHazirlik() {
        assertEquals(2500, Settings.recommendedKbps(Quality.P720, 30))
        assertEquals(6750, Settings.recommendedKbps(Quality.P1080, 60))
        assertFalse(Settings().ready)
        assertTrue(Settings(streamKey = "abc").ready)
    }
}
