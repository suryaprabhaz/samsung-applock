package com.rizz.rock

import androidx.biometric.BiometricManager.Authenticators.*
import org.junit.Assert.*
import org.junit.Test

class AuthModeTest {
    private val original=Config(apps=mapOf("a" to 30,"b" to 0),strong=setOf("b"))

    @Test fun oldRulesKeepSecurityAndOptInIsPerProfile() {
        val prior=Config.read(original.json().apply { remove("face") })
        assertEquals(AuthMode.STANDARD,prior.mode("a"))
        assertEquals(AuthMode.STRONG,prior.mode("b"))
        val work=prior.activate(1).withMode("b",AuthMode.FACE)
        assertEquals(AuthMode.STANDARD,work.mode("a"))
        val personal=Config.read(work.json()).activate(0)
        assertEquals(original.rules,personal.rules)
        assertEquals(AuthMode.FACE,personal.activate(1).mode("b"))
        assertEquals(original.rules,work.withMode("b",AuthMode.STRONG).rules)
        assertEquals(AuthMode.STANDARD,work.withMode("b",AuthMode.STANDARD).mode("b"))
        val clean=personal.forget("b")
        assertTrue(clean.strong.isEmpty() && clean.activate(1).face.isEmpty())
    }

    @Test fun rejectOverlappingOrOrphanedModes() {
        for(id in listOf("b","missing")) {
            assertTrue(runCatching { Config.read(original.copy(face=setOf(id)).json()) }.isFailure)
        }
    }

    @Test fun fallbackIsLimitedToStandard() {
        assertEquals(BIOMETRIC_STRONG or DEVICE_CREDENTIAL,AuthMode.STANDARD.authenticators(true))
        assertEquals(BIOMETRIC_STRONG,AuthMode.STANDARD.authenticators(false))
        assertEquals(listOf(AuthMode.STANDARD),AuthMode.entries.filter { it.fallback })
        for(modern in listOf(false,true)) {
            assertEquals(BIOMETRIC_STRONG,AuthMode.STRONG.authenticators(modern))
            assertEquals(BIOMETRIC_WEAK,AuthMode.FACE.authenticators(modern))
        }
    }
}
