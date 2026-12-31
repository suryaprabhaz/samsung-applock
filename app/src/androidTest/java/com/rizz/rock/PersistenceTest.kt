package com.rizz.rock

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.Assume.assumeTrue
import kotlinx.coroutines.*
import java.io.File

class PersistenceTest {
    private val app get()=InstrumentationRegistry.getInstrumentation().targetContext.rock
    // This method runs inside both APK versions. Use the stable v1.4.3 JSON format.
    private fun sample()=Config.read(org.json.JSONObject("""
        {"schema":2,"apps":{"test.notes":0},"strong":["test.notes"],"grace":15,
         "profile":2,"saved":{
           "0":{"apps":{"test.notes":30},"strong":["test.notes"],"grace":0},
           "1":{"apps":{"test.notes":30},"strong":[],"face":["test.notes"],"grace":15}},
         "days":7,"theme":2,"ready":true,"places":{"Home":[1.2,3.4],"Hostel":[2.3,4.5]},
         "hash":"","salt":"","history":[],"failures":0,"until":0,"boot":-1}
    """))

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
        if(stage=="verify") runBlocking { withTimeout(15000) { app.awaitRules() } }
        if(stage=="seed") {
            assertFalse(app.data.ready)
            runBlocking { withContext(Dispatchers.Main) { assertTrue(app.update(sample()).await()) } }
        }
        assertEquals(sample(),app.data)
        assertFalse(app.broken)
    }
}
