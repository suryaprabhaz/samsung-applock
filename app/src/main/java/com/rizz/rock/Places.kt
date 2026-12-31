package com.rizz.rock

import android.Manifest.permission.*
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.*
import android.os.*
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.*

data class Point(val lat:Double,val lon:Double)

internal object LocationPolicy {
    const val radius=150f
    const val freshness=30_000L
    fun reliable(age:Long,accuracy:Float,mock:Boolean)=
        !mock && age in 0L until freshness && accuracy in 0.1f..40f
    fun inside(distance:Float,accuracy:Float,speed:Float)=
        speed in 0f..3f && distance+accuracy<radius
}

class FenceEvent:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        // A delayed enter must never establish trust. Exits only revoke.
        if(!intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING,false))
            context.rock.places.invalidate()
    }
}

@SuppressLint("MissingPermission")
class Places(private val app:Rock):LocationListener {
    private val manager=app.getSystemService(LocationManager::class.java)!!
    private var active:Map<String,Point>?=null
    private var validUntil=0L
    private var latest=0L
    fun permitted()=app.checkSelfPermission(ACCESS_FINE_LOCATION)==PERMISSION_GRANTED &&
        app.checkSelfPermission(ACCESS_BACKGROUND_LOCATION)==PERMISSION_GRANTED
    fun trusted()=SystemClock.elapsedRealtime()<validUntil && active==app.data.places &&
        permitted() && runCatching { manager.isLocationEnabled }.getOrDefault(false)
    fun invalidate() {
        validUntil=0
        latest=SystemClock.elapsedRealtime()
        app.engine.revokeBackground()
    }
    private fun alert(name:String)=PendingIntent.getBroadcast(app,if(name=="Home") 1 else 2,
        Intent(app,FenceEvent::class.java),if(Build.VERSION.SDK_INT>=31) PendingIntent.FLAG_MUTABLE else 0)

    fun refresh() {
        val target=if(app.online && permitted()) app.data.places else emptyMap()
        if(active==target) return
        invalidate()
        active=null
        runCatching { manager.removeUpdates(this) }
        for(name in listOf("Home","Hostel")) runCatching { manager.removeProximityAlert(alert(name)) }
        if(target.isEmpty()) { active=target;return }
        try {
            for((name,p) in target) manager.addProximityAlert(p.lat,p.lon,LocationPolicy.radius,-1,alert(name))
            manager.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER,0L,0f,this,Looper.getMainLooper())
            active=target
        } catch(_:RuntimeException) { invalidate() }
    }
    @Suppress("DEPRECATION")
    private fun accurate(fix:Location)=fix.hasAccuracy() && LocationPolicy.reliable(
        SystemClock.elapsedRealtime()-fix.elapsedRealtimeNanos/1_000_000,fix.accuracy,fix.isFromMockProvider)

    override fun onLocationChanged(fix:Location) {
        val at=fix.elapsedRealtimeNanos/1000000
        if(at<=latest) return
        if(!trusted()) app.engine.revokeBackground()
        latest=at
        val inside=accurate(fix) && active?.values?.any { p ->
            val distance=FloatArray(1)
            Location.distanceBetween(p.lat,p.lon,fix.latitude,fix.longitude,distance)
            LocationPolicy.inside(distance[0],fix.accuracy,fix.speed)
        }==true
        if(!inside) invalidate()
        else validUntil=at+LocationPolicy.freshness
    }
    override fun onProviderDisabled(provider:String)=invalidate()
    override fun onProviderEnabled(provider:String) {}
    @Deprecated("Legacy callback")
    override fun onStatusChanged(provider:String,status:Int,extras:Bundle?) {}

    suspend fun current():Point? {
        if(!permitted()) return null
        return withTimeoutOrNull(15000L) {
            suspendCancellableCoroutine<Point?> { continuation ->
                val cancel=CancellationSignal()
                continuation.invokeOnCancellation { cancel.cancel() }
                try {
                    LocationManagerCompat.getCurrentLocation(manager,LocationManager.GPS_PROVIDER,cancel,app.mainExecutor) { fix ->
                        continuation.resumeWith(Result.success(fix?.takeIf(::accurate)?.let { Point(it.latitude,it.longitude) }))
                    }
                } catch(_:RuntimeException) { continuation.resumeWith(Result.success(null)) }
            }
        }
    }
}
