package com.rizz.rock

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.*
import org.junit.Test

class AuditTest {
    @Test fun qrIsReadableAndMatchesRecipient() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val qr=requireNotNull(ctx.getDrawable(R.drawable.support_qr))
        for(w in listOf(174,348,457)) {
            val bmp=Bitmap.createBitmap(w,w,Bitmap.Config.ARGB_8888)
            qr.setBounds(0,0,w,w)
            qr.draw(Canvas(bmp))
            val pixels=IntArray(w*w)
            bmp.getPixels(pixels,0,w,0,0,w,w)
            val bits=BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w,w,pixels)))
            val result=MultiFormatReader().decode(bits)
            assertEquals(BarcodeFormat.QR_CODE,result.barcodeFormat)
            val uri=android.net.Uri.parse(result.text)
            assertEquals("upi",uri.scheme)
            assertEquals("pay",uri.authority)
            for(key in listOf("pa","pn","cu","tn")) assertEquals(paymentRequest(50).getQueryParameter(key),uri.getQueryParameter(key))
            assertNull(uri.getQueryParameter("am"))
        }
    }
    @Test fun untrustedPaymentNeverConfirmsSettlement() {
        val state=Donation()
        state.returned(false,"Status=SUCCESS&txnId=do-not-store")
        assertTrue(state.awaiting && state.notice.contains("unverified"))
        state.returned(true,null)
        assertTrue(state.notice.contains("closed"))
        state.returned(false,"status=FAILURE")
        assertTrue(state.notice.contains("failure"))
    }
    @Test fun legacyMigrationAndProfileRoundTrip() {
        val before=Config(apps=mapOf("first" to 30),strong=setOf("first"),ready=true)
        val legacy=before.json().apply {put("schema",1);remove("profile");remove("saved")}
        assertEquals(before,Config.read(legacy))
        val updated=before.activate(1).activate(2).copy(grace=60,places=mapOf("Hostel" to Point(1.2,3.4)))
        assertEquals(updated,Config.read(updated.json()))
        assertEquals(before.rules,Config.read(updated.json()).activate(0).rules)
        assertTrue(runCatching {Config.read(updated.json().put("profile",4))}.isFailure)
    }
}
