package com.rizz.rock

import org.junit.Test
import org.junit.Assert.*

class SupportTest {
    @Test fun qrTapOpensOnceWithoutAnAmount() {
        val state=Donation()
        val opened=mutableListOf<android.net.Uri>()
        state.open(null) { throw android.content.ActivityNotFoundException() }
        assertFalse(state.awaiting)
        repeat(2) { state.open(null) { opened.add(it) } }
        assertTrue(state.awaiting)
        val uri=opened.single()
        assertEquals("upi",uri.scheme)
        assertEquals("pay",uri.authority)
        assertEquals("rizzzuu@ybl",uri.getQueryParameter("pa"))
        assertEquals("INR",uri.getQueryParameter("cu"))
        assertNull(uri.getQueryParameter("am"))
        assertNull(uri.getQueryParameter("mam"))
    }

    @Test fun verifyDonationRouteWithoutSendingPayment() {
        val intentUri=paymentRequest(125)
        assertEquals("upi",intentUri.scheme)
        assertEquals("pay",intentUri.authority)
        assertEquals("rizzzuu@ybl",intentUri.getQueryParameter("pa"))
        assertEquals("125.00",intentUri.getQueryParameter("am"))
        assertEquals("INR",intentUri.getQueryParameter("cu"))
        assertTrue(runCatching{paymentRequest(0)}.isFailure)
        assertTrue(runCatching{paymentRequest(10001)}.isFailure)
    }
}
