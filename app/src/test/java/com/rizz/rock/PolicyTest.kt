package com.rizz.rock

import org.junit.Test
import org.junit.Assert.*

class PolicyTest {
    @Test fun noInventoryNoChargeAndRollingDailyLimit() {
        var now=1000L
        var previous=0L
        fun limit()=DailySupport({previous},{previous=it},{now})
        val gate=limit()
        assertTrue(gate.request(null).contains("No advertisement"))
        gate.request { _,close -> close() }
        assertEquals(0L,previous)
        gate.request { shown,close -> shown();close() }
        assertEquals(now,previous)
        now=900L
        assertTrue(limit().request(null).contains("limit"))
        now=1000L+86_399_999L
        assertTrue(limit().request(null).contains("limit"))
        now++
        assertTrue(limit().request(null).contains("No advertisement"))
    }
    private val first=Config(apps=mapOf("A" to 30,"B" to 0),strong=setOf("B"),grace=30)
    @Test fun profileIsolation() {
        val second=first.activate(1)
        assertEquals(first.rules,second.rules)
        val edited=second.copy(apps=mapOf("B" to -1),grace=0,strong=emptySet())
        val third=edited.activate(2).copy(grace=300)
        assertEquals(first.rules,third.activate(0).rules)
        assertEquals(edited.rules,third.activate(0).activate(1).rules)
        assertEquals(300,third.activate(1).activate(2).grace)
        assertTrue(runCatching {third.activate(-1)}.isFailure)
    }
    @Test fun removalOnlyDeletesOnePackageAcrossAllProfiles() {
        val all=first.activate(2).activate(1).forget("B")
        for(i in 0..2) {
            assertEquals(mapOf("A" to 30),all.activate(i).apps)
            assertTrue(all.activate(i).strong.isEmpty())
        }
        assertEquals(all,all.forget("missing"))
    }
    @Test fun uninstallInvalidatesOnlyMatchingGrantsAndChallenges() {
        val engine=Engine({true}) { 0L }
        val a=engine.observe("A",true)!!
        assertTrue(engine.begin(a))
        assertTrue(engine.resolve(a,true,"system",-1))
        val b=engine.observe("B",true)!!
        assertTrue(engine.begin(b))
        engine.forget("B")
        assertFalse(engine.resolve(b,true,"system",30))
        assertNull(engine.observe("A",true))
        engine.forget("A")
        assertNotNull(engine.observe("A",true))
    }
}
