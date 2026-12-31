package com.rizz.rock

import org.junit.Assert.*
import org.junit.Test

class ReliabilityTest {
    @Test fun lateCoverStopOnlyRetriesTheCurrentVisibleTargetOnce() {
        val a=Challenge("a",0)
        val b=Challenge("b",0)
        val handoff=CoverHandoff()
        handoff.observe(a,a)
        assertTrue(handoff.stopped(a,a))
        assertFalse(handoff.stopped(a,a))
        handoff.observe(a,a)
        assertFalse(handoff.stopped(a,b))
        handoff.observe(a,a)
        handoff.observe(null,a)
        assertFalse(handoff.stopped(a,null))
        handoff.observe(b,b)
        handoff.shown()
        assertFalse(handoff.stopped(b,b))
    }
    @Test fun immediatelyDisplacedCoverGetsOneBoundedRecovery() {
        val a=Challenge("a",0)
        val b=Challenge("b",0)
        val handoff=CoverHandoff()
        assertFalse(handoff.stopped(a,null,10))
        assertFalse(handoff.stopped(a,b,10))
        assertTrue(handoff.stopped(a,a,200))
        handoff.shown()
        assertFalse(handoff.stopped(a,a,300))
        assertFalse(handoff.stopped(b,b,1501))
        assertFalse(handoff.stopped(b,b,-1))
    }
    @Test fun recoveryUsesOnlyLatestRecentResumedTask() {
        val sample=RecentTask(10000L)
        sample.event(5999L,"too old",true)
        sample.event(10001L,"future",true)
        assertNull(sample.candidate)
        sample.event(7500L,"home",true)
        sample.event(9000L,"notes",true)
        sample.event(8500L,"stale",true)
        sample.event(9200L,"home",false)
        assertEquals("notes",sample.candidate)
        sample.event(9300L,"notes",false)
        assertNull(sample.candidate)
        sample.event(9500L,"notes",true)
        sample.event(9600L,"gate",true)
        assertEquals("gate",sample.candidate)
    }
    @Test fun overlappingProtectedAppsCannotUseStaleSuccess() {
        var now=0L
        val engine=Engine { now }
        repeat(100) {
            val a=engine.observe("a",true)!!
            assertTrue(engine.begin(a))
            now+=5
            val b=engine.observe("b",true)!!
            assertTrue(engine.begin(b))
            assertFalse(engine.resolve(a,true,"biometric",600))
            assertEquals(b,engine.request)
            assertTrue(engine.resolve(b,true,"biometric",0))
            engine.observe("home",false)
            assertFalse(engine.resolve(b,true,"biometric",600))
        }
    }
    @Test fun disconnectInvalidatesGrantAndPendingAuthentication() {
        val engine=Engine({true}) { 1L }
        val a=engine.observe("a",true)!!
        engine.begin(a)
        engine.resolve(a,true,"pin",-1)
        val b=engine.observe("b",true)!!
        engine.begin(b)
        engine.clear()
        assertFalse(engine.resolve(b,true,"biometric",-1))
        assertNotNull(engine.observe("a",true))
    }
    @Test fun systemOverviewIsADepartureButShadeIsNot() {
        fun ignore(window:String)=WindowPolicy.ignore("com.android.systemui",null,"host",Phase.OPEN,window)
        assertFalse(ignore("com.android.systemui.recents.RecentsActivity"))
        assertTrue(ignore("NotificationShade"))
        assertTrue(ignore("QuickSettings"))
        assertTrue(ignore("VolumeDialog"))
    }
    @Test fun strictTimingOverridesEveryTimer() {
        for(seconds in policies.keys) assertEquals("Immediately on leaving",relockLabel(seconds,false))
        assertEquals("Until screen off",relockLabel(-1,true))
        assertEquals("0.5 seconds after leaving",relockLabel(0,true))
        assertEquals("15 seconds + 0.5 seconds",relockLabel(15,true))
    }
    @Test fun missingSpeedNeedsAdditionalBoundaryMargin() {
        assertTrue(LocationPolicy.inside(20f,20f,null))
        assertFalse(LocationPolicy.inside(60f,20f,null))
        assertFalse(LocationPolicy.inside(1f,5f,Float.NaN))
    }
}
