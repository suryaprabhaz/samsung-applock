package com.rizz.rock

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.*

class StorageTest {
    @Test fun policyAndPin() = runBlocking {
        val app=InstrumentationRegistry.getInstrumentation().targetContext.rock
        withTimeout(15000) { app.awaitRules() }
        val old=app.data
        val salt=java.security.SecureRandom().generateSeed(16)
        val pin=(100000+java.security.SecureRandom().nextInt(900000)).toString()
        val data=old.copy(hash=Pin.derive(pin,salt).encode(),salt=salt.encode(),failures=0,until=0,boot=app.boot)
        assertEquals(data,Config.read(data.json()))
        withContext(Dispatchers.Main) {
            try {
                assertTrue(app.update(data).await())
                assertFalse(app.verify("000000"))
                assertEquals(1,app.data.failures)
                assertTrue(app.verify(pin))
                assertEquals(0,app.data.failures)
            } finally { app.update(old).await() }
        }
        Unit
    }
}
