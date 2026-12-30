package com.rizz.rock

import org.junit.Test
import org.junit.Assert.*

class SupportTest {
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
