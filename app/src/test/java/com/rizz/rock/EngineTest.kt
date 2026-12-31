package com.rizz.rock

import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    private var now=0L
    private var trusted=false
    private val engine=Engine({trusted}) { now }
    private fun request(app:String="A")=engine.observe(app,true)!!
    private fun grant(grace:Int=0) {
        val c=request()
        assertTrue(engine.begin(c))
        assertTrue(engine.resolve(c,true,"system",grace))
    }
    @Test fun duplicateEvents() {
        val c=request()
        repeat(100) { assertNull(engine.observe("A",true)) }
        assertTrue(engine.begin(c))
        assertFalse(engine.begin(c))
    }
    @Test fun staleCallback() {
        val a=request()
        engine.begin(a)
        val b=request("B")
        engine.begin(b)
        assertFalse(engine.resolve(a,true,"system",0))
        assertEquals(b,engine.request)
    }
    @Test fun forgedSuccess() { assertFalse(engine.resolve(request(),true,"",0)) }
    @Test fun packageIsolation() { grant(-1);assertEquals("B",request("B").app) }
    @Test fun resetDuringChallenge() {
        val c=request()
        engine.begin(c)
        engine.clear()
        engine.begin(request())
        assertFalse(engine.resolve(c,true,"",0))
    }
    @Test fun failureAndRetry() {
        val c=request()
        engine.begin(c)
        assertFalse(engine.resolve(c,false,"",0))
        assertEquals(Phase.RETRY,engine.phase)
        assertTrue(engine.begin(c))
        assertTrue(engine.resolve(c,true,"",0))
        assertFalse(engine.resolve(c,true,"",0))
    }
    @Test fun immediate() { grant();assertNull(engine.observe("A",true));engine.observe("Home",false);request() }
    @Test fun graceBoundary() {
        trusted=true
        for (seconds in listOf(15,30,60,300,600)) {
            engine.clear()
            grant(seconds)
            now+=999999
            engine.observe("Home",false)
            now+=seconds*1000+499
            assertNull(engine.observe("A",true))
            engine.observe("Home",false)
            now+=seconds*1000+500
            request()
        }
    }
    @Test fun screenOff() {
        trusted=true
        grant(-1)
        engine.observe("Home",false)
        now+=86400000
        assertNull(engine.observe("A",true))
        engine.clear()
        request()
    }
    @Test fun trustedImmediateRuleGetsExactlyHalfASecond() {
        trusted=true
        grant()
        engine.observe("Home",false)
        now+=499
        assertNull(engine.observe("A",true))
        engine.observe("Home",false)
        now+=500
        request()
    }
    @Test fun strictOnEitherSideOfSwitch() {
        for(delay in listOf(-1,0,600)) for(atExit in listOf(true,false)) {
            engine.clear()
            trusted=atExit
            grant(delay)
            engine.observe("Home",false)
            trusted=!atExit
            request()
        }
    }
    @Test fun delayedFenceCannotReviveGrantOrInterruptFront() {
        trusted=true
        grant(600)
        engine.revokeBackground()
        assertNull(engine.observe("A",true))
        engine.observe("Home",false)
        engine.revokeBackground()
        request()
    }
    @Test fun coldAndRepeatedLaunches() {
        repeat(100) {
            val cold=Engine { now }
            val c=cold.observe("A",true)!!
            assertEquals(now,c.detected)
            assertTrue(cold.begin(c))
            assertTrue(cold.resolve(c,true,"system",60))
            now++
            assertNull(cold.observe("A",true))
            cold.observe("Home",false)
            assertNotNull(cold.observe("A",true))
        }
    }
    @Test fun pinBoundaries() {
        assertFalse(Pin.valid("12345"))
        assertFalse(Pin.valid("12345a"))
        assertTrue(Pin.valid("000000"))
        assertFalse(Pin.valid("0".repeat(17)))
        assertEquals(0L,Pin.delay(2))
        assertEquals(5000L,Pin.delay(3))
        assertEquals(640000L,Pin.delay(100))
    }
    @Test fun saltIsolation() {
        assertFalse(Pin.derive("123456",ByteArray(16)).contentEquals(Pin.derive("123456",ByteArray(16){1})))
    }
}
