package com.anatomi.app

import com.anatomi.app.domain.ReviewRating
import com.anatomi.app.domain.Sm2Scheduler
import com.anatomi.app.ui.viewer3d.AnatomyMetadataResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLogicTest {

    @Test
    fun sm2SchedulerAdvancesAndResetsOnLapse() {
        val now = 1_700_000_000_000L
        val first = Sm2Scheduler.schedule("cor", null, ReviewRating.GOOD, now)
        assertEquals(1, first.repetitions)
        assertEquals(1, first.intervalDays)
        assertFalse(Sm2Scheduler.isDue(first, now + 1000L))

        val second = Sm2Scheduler.schedule("cor", first, ReviewRating.GOOD, now)
        assertEquals(2, second.repetitions)
        assertEquals(6, second.intervalDays)

        val lapse = Sm2Scheduler.schedule("cor", second, ReviewRating.AGAIN, now)
        assertEquals(0, lapse.repetitions)
        assertEquals(1, lapse.intervalDays)
        assertTrue(lapse.easeFactor >= 1.3f)
    }

    @Test
    fun metadataResolverClassifiesRealGlbLayers() {
        assertEquals("kas", AnatomyMetadataResolver.glbSystemForLayer("kas_deep"))
        assertEquals("kas", AnatomyMetadataResolver.glbSystemForLayer("kas_superficial"))
        assertEquals("kas", AnatomyMetadataResolver.glbSystemForLayer("cover"))
        assertEquals("iskelet", AnatomyMetadataResolver.glbSystemForLayer("iskelet"))
        assertEquals("cover", AnatomyMetadataResolver.classifySubLayer("kas", "Inguinal ligament.l"))
        assertEquals("kas_deep", AnatomyMetadataResolver.classifySubLayer("kas", "Pectoralis minor muscle.r"))
        assertEquals("kas_superficial", AnatomyMetadataResolver.classifySubLayer("kas", "External abdominal oblique muscle.l"))
    }
}
