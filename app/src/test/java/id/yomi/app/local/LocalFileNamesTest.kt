// app/src/test/java/id/yomi/app/local/LocalFileNamesTest.kt
package id.yomi.app.local

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test


class LocalFileNamesTest {
    @Test fun videoExtensionsAreCaseInsensitive() {
        assertTrue(LocalFileNames.isVideo("a.MKV"))
        assertTrue(LocalFileNames.isVideo("a.mp4"))
        assertFalse(LocalFileNames.isVideo("a.srt"))
        assertFalse(LocalFileNames.isVideo("mkv"))
        assertFalse(LocalFileNames.isVideo("a.jpg"))
    }

    @Test fun stripExtension() {
        assertEquals("Ep 01", LocalFileNames.stripExtension("Ep 01.mkv"))
        assertEquals("a.b", LocalFileNames.stripExtension("a.b.mp4"))
        assertEquals("tanpa", LocalFileNames.stripExtension("tanpa"))
        assertEquals("Ep 1.5 final", LocalFileNames.stripExtension("Ep 1.5 final"))
    }

    @Test fun coverNames() {
        assertTrue(LocalFileNames.isCover("cover.jpg"))
        assertTrue(LocalFileNames.isCover("Poster.PNG"))
        assertTrue(LocalFileNames.isCover("folder.webp"))
        assertFalse(LocalFileNames.isCover("cover.mkv"))
        assertFalse(LocalFileNames.isCover("episode1.jpg"))
        assertTrue(LocalFileNames.coverRank("cover.jpg") < LocalFileNames.coverRank("poster.jpg"))
    }

    @Test fun hiddenFiles() {
        assertTrue(LocalFileNames.isHidden(".nomedia"))
        assertFalse(LocalFileNames.isHidden("a.mkv"))
    }

    @Test fun naturalOrderComparesNumbersAsNumbers() {
        val sorted = listOf("Ep10", "Ep2", "ep1", "Ep02a", "Ep100").sortedWith(LocalFileNames.natural)
        assertEquals(listOf("ep1", "Ep2", "Ep02a", "Ep10", "Ep100"), sorted)
    }

    @Test fun naturalOrderIgnoresCaseAndHandlesPrefixes() {
        assertTrue(LocalFileNames.natural.compare("a", "B") < 0)
        assertTrue(LocalFileNames.natural.compare("ep", "ep1") < 0)
        assertEquals(0, LocalFileNames.natural.compare("Ep1", "ep1"))
        assertTrue(LocalFileNames.natural.compare("Ep01", "Ep1") == 0)
    }

    @Test fun folderLabelStripsVolumePrefix() {
        assertEquals("Yomi/localanime", LocalFileNames.folderLabel("primary:Yomi/localanime"))
        assertEquals("Anime", LocalFileNames.folderLabel("1234-ABCD:Anime/"))
        assertEquals("Penyimpanan utama", LocalFileNames.folderLabel("primary:"))
        assertEquals("raw", LocalFileNames.folderLabel("raw"))
    }

    @Test fun localAnimeFolderNameIgnoresCaseAndSpaces() {
        assertTrue(LocalFileNames.isLocalAnimeFolder("localanime"))
        assertTrue(LocalFileNames.isLocalAnimeFolder(" LocalAnime "))
        assertFalse(LocalFileNames.isLocalAnimeFolder("local anime"))
        assertFalse(LocalFileNames.isLocalAnimeFolder("download"))
    }
}
