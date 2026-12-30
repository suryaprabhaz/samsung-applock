package com.rizz.rock

import org.junit.Assert.*
import org.junit.Test

class TransitionsTest {
    private val engine=Engine{0L}
    private val target="com.example.notes"
    private fun event(p:String,window:String="Activity"):Challenge? {
        if(WindowPolicy.ignore(p,"com.samsung.android.honeyboard","com.rizz.rock",engine.phase,window)) return null
        return engine.observe(p,p==target)
    }
    @Test fun samsungAuthenticationWindowsDoNotCauseReentry() {
        val c=event(target)!!
        assertTrue(engine.begin(c))
        listOf("com.rizz.rock","com.android.systemui","com.samsung.android.biometrics.app.setting",
            "com.samsung.android.honeyboard","com.samsung.android.authfw").forEach { event(it) }
        event("com.android.settings","ConfirmLockPassword")
        assertTrue(engine.resolve(c,true,"system",0))
        repeat(10){event("com.samsung.android.biometrics.app.setting");assertNull(event(target))}
        assertEquals(Phase.OPEN,engine.phase)
        event("com.sec.android.app.launcher")
        assertNotNull(event(target))
    }
    @Test fun realSettingsVisitStillRevokes() {
        val c=event(target)!!
        engine.begin(c)
        event("com.android.settings","Settings")
        assertFalse(engine.resolve(c,true,"system",0))
        assertNotEquals(c,event(target))
    }
    @Test fun cancellationAndRetryStayOnSameChallenge() {
        val c=event(target)!!
        engine.begin(c)
        engine.resolve(c,false,"system",0)
        event("com.android.systemui")
        assertNull(event(target))
        assertTrue(engine.begin(c))
        assertTrue(engine.resolve(c,true,"PIN",0))
        assertNull(event(target))
    }
}
