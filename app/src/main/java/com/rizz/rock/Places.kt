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
import kotlinx.coroutines.channels.Channel

data class Point(val lat:Double,val lon:Double)

internal object LocationPolicy {
    const val radius=150f
    const val freshness=30_000L
    fun reliable(age:Long,accuracy:Float,mock:Boolean)=
        !mock && age in 0L until freshness && accuracy in 0.1f..40f
    fun inside(distance:Float,accuracy:Float,speed:Float?)=
        if(speed==null) distance+accuracy<radius/2 else speed in 0f..3f && distance+accuracy<radius
}

class FenceEvent:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        // A delayed enter must never establish trust. Exits only revoke.
        val places=context.rock.places
        if(!intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING,false)) places.invalidate()
        else places.confirmEntry()
    }
}

@SuppressLint("MissingPermission")
class Places(private val app:Rock):LocationListener {
    private val manager=app.getSystemService(LocationManager::class.java)!!
    private var active:Map<String,Point>?=null
    private var validUntil=0L
    private var lastCheck=-60_000L
    private var expiry:Job?=null
    val confirmed=androidx.compose.runtime.mutableStateOf(false)
    private var latest=0L
    private var confirmation:Job?=null
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private fun available()=permitted() && runCatching { manager.isLocationEnabled }.getOrDefault(false)
    fun permitted()=app.checkSelfPermission(ACCESS_FINE_LOCATION)==PERMISSION_GRANTED &&
        app.checkSelfPermission(ACCESS_BACKGROUND_LOCATION)==PERMISSION_GRANTED
    fun trusted()=SystemClock.elapsedRealtime()<validUntil && active==app.data.places &&
        available()
    fun invalidate() {
        confirmation?.cancel()
        expiry?.cancel()
        confirmed.value=false
        validUntil=0
        latest=SystemClock.elapsedRealtime()
        app.engine.revokeBackground()
    }
    private fun alert(name:String)=PendingIntent.getBroadcast(app,if(name=="Home") 1 else 2,
        Intent(app,FenceEvent::class.java),if(Build.VERSION.SDK_INT>=31) PendingIntent.FLAG_MUTABLE else 0)

    // At most one bounded network refresh per minute, only on protected launches.
    // An expired grant is never revived while waiting for a position.
    fun refreshIfNeeded() {
        if(app.data.places.isEmpty() || trusted()) return
        val now=SystemClock.elapsedRealtime()
        if(now-lastCheck<60_000L) return
        lastCheck=now
        if(active!=app.data.places || !available()) refresh() else confirmEntry()
    }
    fun refresh() {
        val target=if(app.online && available() && !app.broken) app.data.places else emptyMap()
        if(active==target) return
        invalidate()
        active=null
        unregister()
        if(target.isEmpty()) { active=target;return }
        try {
            for((name,p) in target) manager.addProximityAlert(p.lat,p.lon,LocationPolicy.radius,-1,alert(name))
            manager.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER,0L,0f,this,Looper.getMainLooper())
            active=target
            confirmEntry()
        } catch(_:RuntimeException) { unregister(); invalidate() }
    }
    private fun unregister() {
        runCatching { manager.removeUpdates(this) }
        for(name in listOf("Home","Hostel")) runCatching { manager.removeProximityAlert(alert(name)) }
    }
    // System entry is a hint. A fresh independent reading must confirm it.
    fun confirmEntry() {
        if(active.isNullOrEmpty() || !app.online || !available() || confirmation?.isActive==true) return
        lastCheck=SystemClock.elapsedRealtime()
        confirmation=scope.launch {
            withTimeoutOrNull(8_000L) { sample(LocationManager.NETWORK_PROVIDER) }?.let(::onLocationChanged)
        }
    }
    @Suppress("DEPRECATION")
    private fun accurate(fix:Location)=fix.hasAccuracy() && LocationPolicy.reliable(
        SystemClock.elapsedRealtime()-fix.elapsedRealtimeNanos/1_000_000,fix.accuracy,fix.isFromMockProvider)

    override fun onLocationChanged(fix:Location) {
        if(active.isNullOrEmpty() || !available()) { invalidate();return }
        val at=fix.elapsedRealtimeNanos/1000000
        if(at<=latest) return
        if(!trusted()) app.engine.revokeBackground()
        latest=at
        val inside=accurate(fix) && active?.values?.any { p ->
            val distance=FloatArray(1)
            Location.distanceBetween(p.lat,p.lon,fix.latitude,fix.longitude,distance)
            LocationPolicy.inside(distance[0],fix.accuracy,if(fix.hasSpeed()) fix.speed else null)
        }==true
        if(!inside) invalidate()
        else {
            validUntil=at+LocationPolicy.freshness
            confirmed.value=true
            expiry?.cancel()
            expiry=scope.launch {
                delay((validUntil-SystemClock.elapsedRealtime()).coerceAtLeast(1L))
                if(!trusted()) invalidate()
            }
        }
    }
    override fun onProviderDisabled(provider:String)=invalidate()
    override fun onProviderEnabled(provider:String) {}
    @Deprecated("Legacy callback")
    override fun onStatusChanged(provider:String,status:Int,extras:Bundle?) {}

    private suspend fun sample(provider:String):Location? = suspendCancellableCoroutine { continuation ->
        val cancel=CancellationSignal()
        continuation.invokeOnCancellation { cancel.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(manager,provider,cancel,app.mainExecutor) { fix ->
                if(continuation.isActive) continuation.resumeWith(Result.success(fix))
            }
        } catch(_:RuntimeException) {
            if(continuation.isActive) continuation.resumeWith(Result.success(null))
        }
    }

    // Only a user-initiated enrollment can activate GPS.
    suspend fun current():Point? {
        if(!available()) return null
        return withTimeoutOrNull(15_000L) {
            val results=Channel<Location?>(2)
            val jobs=listOf(LocationManager.NETWORK_PROVIDER,LocationManager.GPS_PROVIDER).map { provider ->
                launch { results.send(sample(provider)) }
            }
            try {
                repeat(jobs.size) {
                    val fix=results.receive()
                    if(fix!=null && available() && accurate(fix) && fix.speed in 0f..3f)
                        return@withTimeoutOrNull Point(fix.latitude,fix.longitude)
                }
                null
            } finally { jobs.forEach { it.cancel() } }
        }
    }
}
