package com.rizz.rock

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest
import java.io.File

class UpdatesTest {
    private fun row(tag:String="v1.3.0",preview:Boolean=false,draft:Boolean=false,name:String="rock-$tag-release.apk",digest:String="a".repeat(64))=
        """{"tag_name":"$tag","draft":$draft,"prerelease":$preview,"assets":[{"size":1234,"name":"$name","digest":"sha256:$digest","browser_download_url":"https://example.org"}]}"""
    @Test fun chooseRelease() {
        val text="[${row()},${row("v1.10.0",true)},${row("v9.0.0",draft=true)}]"
        assertEquals("v1.3.0",ReleaseSource.newest(text,false,"1.2.0")!!.tag)
        assertEquals("v1.10.0",ReleaseSource.newest(text,true,"1.2.0")!!.tag)
        assertEquals("https://github.com/suryaprabhaz/samsung-applock/releases/download/v1.10.0/rock-v1.10.0-release.apk",ReleaseSource.newest(text,true,"1.2.0")!!.link)
        assertNull(ReleaseSource.newest(text,true,"1.10.0"))
    }
    @Test fun refuseBadMetadata() {
        assertNull(ReleaseSource.newest("[${row(name="../bad.apk")},${row(digest="bad")},${row(tag="v0.1.0")}]",true,"1.0.0"))
    }
    @Test fun refuseReinstallAndWrongHash() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File(ctx.applicationInfo.sourceDir)
        val hash=MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString(""){"%02x".format(it)}
        val r=Release("v"+BuildConfig.VERSION_NAME,"app.apk",hash,file.length(),"")
        assertTrue(runCatching { ReleaseSource.verify(ctx,file,r) }.isFailure)
        assertTrue(runCatching { ReleaseSource.verify(ctx,file,r.copy(hash="b".repeat(64))) }.isFailure)
    }
}
