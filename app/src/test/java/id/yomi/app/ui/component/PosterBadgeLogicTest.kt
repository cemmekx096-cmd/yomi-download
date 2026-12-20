package id.yomi.app.ui.component

import id.yomi.app.contract.PosterBadges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PosterBadgeLogicTest {

    @Test
    fun posterKosong_tanpaLencana() {
        assertTrue(posterBadgeSpec(PosterBadges(), showHeart = true).isEmpty)
    }

    @Test
    fun hati_hanyaBilaDisukaiDanLayarMenampilkannya() {
        val badges = PosterBadges(isFavorite = true)
        assertTrue(posterBadgeSpec(badges, showHeart = true).heart)
        assertFalse(posterBadgeSpec(badges, showHeart = false).heart)
        assertFalse(posterBadgeSpec(PosterBadges(isFavorite = false), showHeart = true).heart)
    }

    @Test
    fun angkaEpisodeBaru_sembunyiBilaNolAtauDimatikan() {
        assertEquals(3, posterBadgeSpec(PosterBadges(newEpisodeCount = 3), showHeart = false).newCount)
        assertNull(posterBadgeSpec(PosterBadges(newEpisodeCount = 0), showHeart = false).newCount)
        assertNull(
            posterBadgeSpec(PosterBadges(newEpisodeCount = 3), showHeart = false, showNewEpisodeBadge = false).newCount,
        )
    }

    @Test
    fun persentase_sembunyiBilaNol() {
        assertNull(posterBadgeSpec(PosterBadges(watchedPercent = 0), showHeart = false).percent)
        assertEquals(50, posterBadgeSpec(PosterBadges(watchedPercent = 50), showHeart = false).percent)
    }

    @Test
    fun selesai_menggantikanPersentase() {
        val spec = posterBadgeSpec(PosterBadges(watchedPercent = 100, isCompleted = true), showHeart = false)
        assertTrue(spec.completed)
        assertNull(spec.percent)
    }

    @Test
    fun seratusPersen_dianggapSelesaiMeskiFlagBelumTerisi() {
        val spec = posterBadgeSpec(PosterBadges(watchedPercent = 100, isCompleted = false), showHeart = false)
        assertTrue(spec.completed)
        assertNull(spec.percent)
    }
}
