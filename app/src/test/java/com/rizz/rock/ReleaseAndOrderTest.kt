package com.rizz.rock

import org.junit.Assert.*
import org.junit.Test

class ReleaseAndOrderTest {
    @Test fun versionOrderIsNumeric() {
        assertTrue(versionNumber("v1.10.1")!!>versionNumber("1.9.99")!!)
        assertTrue(versionNumber("2.0.0")!!>versionNumber("1.999.1")!!)
        assertEquals(versionNumber("v1.2.0"),versionNumber("1.2.0"))
    }
    @Test fun malformedTagsAreIgnored() {
        listOf("v","v1.0","1.2.0-beta","-2.1.0","v2/../../x","1.2.0.apk","1111111.0.0").forEach {assertNull(versionNumber(it))}
    }
    private val entries=listOf(Entry("z","Zebra",false,1),Entry("pay","Bank",false,2),Entry("a","Acorn",true,3),
        Entry("m","Messages",false,4),Entry("p","Photos",true,5))
    @Test fun noUsageHistoryRequired() {
        assertEquals(listOf("pay","m","p","a","z"),prioritize(entries,emptySet(),emptyList()).map{it.id})
    }
    @Test fun explicitLocksWinAndEveryAppAppearsOnce() {
        val result=prioritize(entries+entries,setOf("z"),List(100){"p"})
        assertEquals(listOf("z","p","pay","m","a"),result.map{it.id})
    }
    @Test fun orderDoesNotDependOnPackageManagerTraversal() {
        assertEquals(prioritize(entries,setOf("m"),emptyList()),prioritize(entries.reversed(),setOf("m"),emptyList()))
    }
}
