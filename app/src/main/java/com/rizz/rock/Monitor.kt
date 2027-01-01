package com.rizz.rock

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.*
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent

val Context.rock get() = applicationContext as Rock
val Context.keys get() = getSystemService(KeyguardManager::class.java)!!
val Context.awake get() = getSystemService(PowerManager::class.java)!!.isInteractive && !keys.isKeyguardLocked

class Monitor: AccessibilityService() {
    private val main=android.os.Handler(android.os.Looper.getMainLooper())
    private val handoff=CoverHandoff()
    private var lastProtected=-5000L
    private val recovery=SwitchRecovery(this) { app ->
        if(listening && rock.online && !rock.broken && !rock.loading && app in rock.data.apps &&
            !rock.engine.settled(app,true)) {
            // Usage evidence may only require authentication. It cannot grant a session.
            val pending=rock.engine.request
            if(pending?.app!=app || rock.topGate!=pending) {
                cancelRetry()
                previous=app
                if(pending?.app!=app) rock.engine.forget(app)
                val request=rock.engine.observe(app,true) ?: rock.engine.request
                if(request!=null && request.app==app) launchCover(request,0,recovered=true)
            }
        }
    }
    private var watched:Challenge?=null
    private var retries=0
    private var lastChallenge:Challenge?=null
    private val retry=Runnable {
        val c=watched
        if(c!=null && c==rock.engine.request && c.app==previous && rock.visibleGate!=c &&
            rock.online && !rock.broken && awake) {
            if(retries<2) launchCover(c,++retries)
            else rock.launchFailures++
        }
    }
    private fun cancelRetry() {
        main.removeCallbacks(retry)
        watched=null
    }
    private var previous: String? = null
    private var listening=false
    private var lastLaunch=0L
    private var lastEventTime=0L
    private val ime=android.provider.Settings.Secure.DEFAULT_INPUT_METHOD
    private var keyboard:String?=null
    private val input=object:android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
        override fun onChange(selfChange:Boolean) {
            keyboard=runCatching { android.provider.Settings.Secure.getString(contentResolver,ime)?.substringBefore('/') }.getOrNull()
        }
    }
    private val screen=object: BroadcastReceiver() {
        override fun onReceive(context:Context,intent:Intent) {
            if(intent.action==android.location.LocationManager.MODE_CHANGED_ACTION) {
                rock.places.invalidate()
                rock.places.refresh()
            }
            else if (intent.action==Intent.ACTION_SCREEN_OFF) { cancelRetry();rock.lockDeviceSessions() }
            else if (awake) previous?.let { process(it) }
        }
    }
    override fun onServiceConnected() {
        cancelRetry()
        if (!listening) {
            registerReceiver(screen,IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(android.location.LocationManager.MODE_CHANGED_ACTION)
            })
            contentResolver.registerContentObserver(android.provider.Settings.Secure.getUriFor(ime),false,input)
            input.onChange(false)
            listening=true
        }
        rock.lockDeviceSessions()
        lastLaunch=0L
        rock.online=true
        rock.enterManagement={ recovery.cancel();cancelRetry();previous=null;lastProtected=-5000L }
        rock.onCoverShown={ c ->
            if(rock.engine.request==c) {
                cancelRetry()
                handoff.shown()
            }
        }
        rock.onCoverStopped={ c ->
            if(listening && awake) recovery.check()
            if(handoff.stopped(c,rock.engine.request,android.os.SystemClock.elapsedRealtime()-c.detected)) {
                // Allow a queued Home or another-app event to supersede this handoff.
                main.postDelayed({
                    if(previous==c.app && listening && rock.online && awake && rock.engine.request==c &&
                        rock.visibleGate!=c && watched!=c) launchCover(c,0)
                },140L)
            }
        }
        rock.stopMonitoring={ disableSelf() }
        rock.onRulesLoaded={
            if(listening && rock.online) {
                if(awake) previous?.let { process(it) }
                rock.places.refresh()
                rock.log("Monitor connected")
            }
        }
        if(!rock.loading && !rock.broken) rock.onRulesLoaded?.invoke()
    }
    override fun onAccessibilityEvent(e:AccessibilityEvent) {
        if (e.eventType!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val app=e.packageName?.toString() ?: return
        val window=e.className?.toString().orEmpty()
        val guarded=app in rock.data.apps
        if(app==packageName || (!guarded && WindowPolicy.ignore(app,keyboard,packageName,rock.engine.phase,window))) return
        // A same-package window transition is not an app departure. In
        // particular, Samsung can emit these while resizing a task or opening
        // its pop-up view. Keep the existing challenge/session for that app.
        if(guarded && previous==app) {
            if(rock.engine.settled(app,true)) return
            val pending=rock.engine.request
            if(pending?.app==app) {
                // The challenge already owns this protected app. A secondary
                // activity/window from the same package must not replace it.
                if(rock.visibleGate==pending || rock.topGate==pending) return
                val now=android.os.SystemClock.elapsedRealtime()
                if(now-lastLaunch<500L) return
            } else return
        }
        // Pane and dialog changes from background windows are not departures.
        if(!guarded && WindowPolicy.pane(window,e.contentChangeTypes)) return
        if(!guarded && e.eventTime<lastEventTime) return
        lastEventTime=maxOf(lastEventTime,e.eventTime)
        if(previous==app && rock.engine.settled(app,guarded)) return
        if(!awake) return
        if(BuildConfig.DEBUG) android.util.Log.d("RockTiming","window guarded=$guarded phase=${rock.engine.phase}")
        val now=android.os.SystemClock.elapsedRealtime()
        if(guarded || previous?.let { it in rock.data.apps }==true) lastProtected=now
        if(now-lastProtected<4000L) recovery.check()
        if(previous!=app) cancelRetry()
        previous=app
        rock.last=System.currentTimeMillis()
        process(app)
    }
    private fun process(app:String) {
        if (!rock.online || rock.broken || rock.loading) return
        val guarded=app in rock.data.apps
        val next=rock.engine.observe(app,guarded)
        val pending=rock.engine.request
        handoff.observe(pending,rock.visibleGate)
        if(pending!=null && rock.visibleGate==pending) {
            // A task can resume behind the target during overlapping launches.
            // A focus change alone never causes a launch. Require a protected
            // window event and check actual top-resumed state after it settles.
            main.postDelayed({
                if(listening && previous==pending.app && rock.online && awake &&
                    rock.engine.request==pending && rock.visibleGate==pending &&
                    rock.topGate!=pending && watched!=pending) launchCover(pending,0)
            },160L)
        }
        val c=next ?: rock.engine.request?.takeIf {
            it.app==app && rock.visibleGate!=it &&
                (watched!=it || android.os.SystemClock.elapsedRealtime()-lastLaunch>=500)
        }
        if(c!=null) launchCover(c,0)
        if(next!=null && rock.data.places.isNotEmpty()) main.post { rock.places.refreshIfNeeded() }
    }
    private fun launchCover(c:Challenge,attempt:Int,recovered:Boolean=false) {
        val app=c.app
        lastLaunch=android.os.SystemClock.elapsedRealtime()
        main.removeCallbacks(retry)
        watched=c
        retries=attempt
        main.postDelayed(retry,when(attempt){0->220L;1->480L;else->700L})
        try {
            // Only Gate uses this task affinity. A new challenge starts with
            // a fresh activity instead of recreating a stale stopped prompt.
            val fresh=c!=lastChallenge || (attempt==0 && rock.visibleGate==null && rock.engine.phase==Phase.RETRY)
            val intent=Intent(this,Gate::class.java).putExtra("id",c.id.toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            if(fresh) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(intent)
            lastChallenge=c
            if(!recovered && attempt==0) rock.log("Protected launch",app)
        } catch (_: RuntimeException) {
            if(!recovered) rock.log("Cover unavailable",app)
            rock.launchFailures++
        }
    }
    override fun onInterrupt() { /* Interrupt feedback only. Binding is unchanged. */ }
    override fun onUnbind(intent:Intent?):Boolean { disconnect(); return false }
    override fun onDestroy() { disconnect(); super.onDestroy() }
    private fun disconnect() {
        if (listening) {
            cancelRetry()
            recovery.cancel()
            rock.onCoverShown=null
            rock.onCoverStopped=null
            rock.enterManagement=null
            rock.onRulesLoaded=null
            unregisterReceiver(screen)
            listening=false
            rock.stopMonitoring=null
            contentResolver.unregisterContentObserver(input)
            rock.online=false
            rock.lockDeviceSessions()
            rock.places.refresh()
            rock.log("Monitor disconnected")
        }
    }
}
