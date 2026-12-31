package com.rizz.rock

import org.junit.Assert.*
import org.junit.Test

class LocationPolicyTest {
    @Test fun rejectStaleMockUncertainAndFutureFixes() {
        assertTrue(LocationPolicy.reliable(29999,20f,false))
        assertFalse(LocationPolicy.reliable(30000,20f,false))
        assertFalse(LocationPolicy.reliable(-1,20f,false))
        assertFalse(LocationPolicy.reliable(0,1f,true))
        for(error in listOf(0f,41f,Float.NaN)) assertFalse(LocationPolicy.reliable(0,error,false))
    }
    @Test fun wholeAccuracyCircleMustBeInside() {
        assertTrue(LocationPolicy.inside(129f,20f,1f))
        assertFalse(LocationPolicy.inside(130f,20f,1f))
        assertFalse(LocationPolicy.inside(200f,10f,0f))
        assertFalse(LocationPolicy.inside(10f,10f,12f))
    }
}
