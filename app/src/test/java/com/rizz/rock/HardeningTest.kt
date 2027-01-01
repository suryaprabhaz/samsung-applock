package com.rizz.rock

import java.io.File
import java.net.URL
import org.junit.Assert.*
import org.junit.Test

class HardeningTest {
    @Test fun staleAuthenticationTimesOutAndCanRetry() {
        var now=0L
        val engine=Engine { now }
        val c=engine.observe("bank",true)!!
        assertTrue(engine.begin(c))
        now=90000
        assertFalse(engine.resolve(c,true,"PIN",0))
        assertEquals(Phase.RETRY,engine.phase)
        assertTrue(engine.begin(c))
        assertTrue(engine.resolve(c,true,"system",0))
        assertTrue(engine.settled("bank",true))
        engine.clear()
        assertFalse(engine.settled("bank",true))
    }
    @Test fun interruptionsDoNotEndSessions() {
        val e=Engine { 0 }
        val c=e.observe("com.whatsapp",true)!!
        e.begin(c)
        assertTrue(e.resolve(c,true,"system",0))
        for(window in listOf("NotificationShade","QuickSettings","VolumeDialog","StatusBar"))
            assertTrue(WindowPolicy.ignore("com.android.systemui",null,"host",e.phase,window))
        assertTrue(WindowPolicy.ignore("com.google.android.permissioncontroller",null,"host",e.phase,"Permission"))
        assertTrue(WindowPolicy.pane("android.app.AlertDialog",0))
        assertTrue(WindowPolicy.pane("Window",1))
        assertFalse(WindowPolicy.pane("Launcher",0))
        assertNull(e.observe("com.whatsapp",true))
        e.observe("com.sec.android.app.launcher",false)
        assertNotNull(e.observe("com.whatsapp",true))
    }
    @Test fun sameProtectedPackageWindowEventsDoNotExpireOrReplacePendingChallenge() {
        val e=Engine { 0L }
        val first=e.observe("com.example.notes",true)!!
        assertTrue(e.begin(first))
        repeat(30) {
            assertTrue(e.sameProtectedTask("com.example.notes"))
            assertNull(e.observe("com.example.notes",true))
            assertEquals(first,e.request)
        }
        assertTrue(e.resolve(first,true,"biometric",0))
        repeat(20) {
            assertTrue(e.settled("com.example.notes",true))
            assertNull(e.observe("com.example.notes",true))
        }
    }
    @Test fun stalePermissionOrExitCancelsAllBackgroundGrace() {
        val e=Engine({true}) { 100L }
        for(id in listOf("a","b","c")) {
            val c=e.observe(id,true)!!
            e.begin(c)
            e.resolve(c,true,"system",-1)
        }
        e.revokeBackground()
        assertNull(e.observe("c",true))
        assertNotNull(e.observe("b",true))
        assertNotNull(e.observe("a",true))
    }
    @Test fun tamperedConfigurationIsRejected() {
        val data=Config(apps=mapOf("a" to 15),strong=setOf("a"),places=mapOf("Home" to Point(1.0,2.0)))
        for(bad in listOf(data.copy(failures=101),data.copy(theme=999),data.copy(until=-2),
            data.copy(strong=setOf("b")),data.copy(places=mapOf("Home" to Point(100.0,0.0)))))
            assertTrue(runCatching { Config.read(bad.json()) }.isFailure)
    }
    @Test fun allProfilesAndPlacesSurviveRoundTrip() {
        val data=Config(apps=mapOf("a" to 0),strong=setOf("a"),places=mapOf("Home" to Point(1.0,2.0),
            "Hostel" to Point(-1.0,-2.0))).activate(1).copy(grace=60).activate(2).copy(theme=1)
        val restored=Config.read(data.json())
        assertEquals(data,restored)
        for(i in 0..2) assertEquals(data.activate(i),restored.activate(i))
    }
    @Test fun redirectOriginsAreRestricted() {
        assertTrue(ReleaseSource.allowed(URL("https://release-assets.githubusercontent.com/file")))
        for(url in listOf("http://github.com/","https://github.com.attacker.invalid/",
            "https://evil.invalid@github.com/","https://github.com:8080/"))
            assertFalse(ReleaseSource.allowed(URL(url)))
    }
    @Test fun corruptedOrPartialUpdateFailsVerification() {
        val file=File.createTempFile("rock","apk")
        val r=Release("v1.5.0","a.apk","ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",3,"")
        try {
            file.writeText("abc")
            ReleaseSource.verifyBytes(file,r)
            for(bad in listOf("ab","abd","abcd")) {
                file.writeText(bad)
                assertTrue(runCatching { ReleaseSource.verifyBytes(file,r) }.isFailure)
            }
        } finally { file.delete() }
    }
}
