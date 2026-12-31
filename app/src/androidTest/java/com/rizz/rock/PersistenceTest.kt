package com.rizz.rock

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.Assume.assumeTrue
import kotlinx.coroutines.*
import java.io.File

class PersistenceTest {
    private val app get()=InstrumentationRegistry.getInstrumentation().targetContext.rock
    private fun sample()=Config(apps=mapOf("test.notes" to 30),strong=setOf("test.notes"),
        days=7,theme=2,ready=true,places=mapOf("Home" to Point(1.2,3.4),"Hostel" to Point(2.3,4.5)))
        .activate(1).copy(grace=15).activate(2).copy(apps=mapOf("test.notes" to 0))

    @Test fun encryptedStorageRejectsCorruption() {
        val name="instrumentation.bin"
        val file=File(app.noBackupFilesDir,name)
        try {
            Vault(app,name).save(sample())
            assertEquals(sample(),Vault(app,name).load())
            val bytes=file.readBytes()
            assertFalse(String(bytes).contains("test.notes"))
            bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte()
            file.writeBytes(bytes)
            assertTrue(runCatching { Vault(app,name).load() }.isFailure)
            assertArrayEquals(bytes,file.readBytes())
            file.writeBytes(bytes.take(8).toByteArray())
            assertTrue(runCatching { Vault(app,name).load() }.isFailure)
        } finally { file.delete() }
    }

    // Explicitly invoked only on an empty disposable emulator.
    @Test fun upgradeProbe() {
        val stage=InstrumentationRegistry.getArguments().getString("rockStage")
        assumeTrue(stage in listOf("seed","verify"))
        if(stage=="seed") {
            assertFalse(app.data.ready)
            runBlocking { withContext(Dispatchers.Main) { assertTrue(app.update(sample()).await()) } }
        }
        assertEquals(sample(),app.data)
        assertFalse(app.broken)
    }
}
