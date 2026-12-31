package com.rizz.rock

import org.junit.Assert.*
import org.junit.Test

class UpdatePolicyTest {
    @Test fun manualAlwaysBypassesCache() {
        assertFalse(cacheUsable(true,100,99))
        assertTrue(cacheUsable(false,100,99))
        assertFalse(cacheUsable(false,100+checkInterval,100))
        assertFalse(cacheUsable(false,99,100))
    }
    @Test fun remindOrSkipOnlyAffectsOneRelease() {
        assertTrue(suppressNotice("v2",null,"v2",200,100))
        assertFalse(suppressNotice("v2",null,"v2",200,200))
        assertTrue(suppressNotice("v2","v2",null,0,100))
        assertFalse(suppressNotice("v3","v2","v2",200,100))
    }
    private fun release(tag:String,preview:Boolean,hash:String="a".repeat(64))=
        """{"tag_name":"$tag","prerelease":$preview,"assets":[{"name":"rock-$tag-debug.apk","digest":"sha256:$hash","size":1234}]}"""
    @Test fun previewFeedAndChannelSelection() {
        val feed="[${release("v1.4.0",true)},${release("v1.3.0",false)}]"
        assertEquals("v1.4.0",ReleaseSource.newest(feed,true,"1.3.0")?.tag)
        assertNull(ReleaseSource.newest(feed,false,"1.3.0"))
        assertNull(ReleaseSource.newest(feed,true,"1.4.0"))
        assertNull(ReleaseSource.newest("[${release("v1.5.0",true,"bad")}]",true,"1.3.0"))
    }
}
