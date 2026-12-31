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
    private var previous: String? = null
    private var listening=false
    private var lastLaunch=0L
    private val ime=android.provider.Settings.Secure.DEFAULT_INPUT_METHOD
    private var keyboard:String?=null
    private val input=object:android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
        override fun onChange(selfChange:Boolean) {
            keyboard=android.provider.Settings.Secure.getString(contentResolver,ime)?.substringBefore('/')
        }
    }
    private val screen=object: BroadcastReceiver() {
        override fun onReceive(context:Context,intent:Intent) {
            if(intent.action==android.location.LocationManager.MODE_CHANGED_ACTION) rock.places.invalidate()
            else if (intent.action==Intent.ACTION_SCREEN_OFF) rock.lockDeviceSessions()
            else if (awake) previous?.let { process(it) }
        }
    }
    override fun onServiceConnected() {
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
        rock.reset()
        rock.online=true
        rock.places.refresh()
        rock.stopMonitoring={ disableSelf() }
        rock.log("Monitor connected")
    }
    override fun onAccessibilityEvent(e:AccessibilityEvent) {
        if (e.eventType!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val app=e.packageName?.toString() ?: return
        val window=e.className?.toString().orEmpty()
        if (WindowPolicy.ignore(app,keyboard,packageName,rock.engine.phase,window)) return
        // Pane and dialog changes from background windows are not departures.
        if (app !in rock.data.apps && (e.contentChangeTypes!=0 || window.startsWith("android.widget.") ||
            window.startsWith("android.view.") || window.startsWith("android.app.Dialog"))) return
        if(!awake) return
        previous=app
        rock.last=System.currentTimeMillis()
        process(app)
    }
    private fun process(app:String) {
        if (!rock.online || rock.broken) return
        val next=rock.engine.observe(app,app in rock.data.apps)
        val time=android.os.SystemClock.elapsedRealtime()
        val c=next ?: rock.engine.request?.takeIf {
            it.app==app && rock.visibleGate!=it && time-lastLaunch>1000
        } ?: return
        lastLaunch=time
        try {
            startActivity(Intent(this,Gate::class.java).putExtra("id",c.id.toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
            rock.log("Protected launch",app)
        } catch (_: RuntimeException) { rock.reset(); rock.log("Cover unavailable",app) }
    }
    override fun onInterrupt() { /* Interrupt feedback only. Binding is unchanged. */ }
    override fun onUnbind(intent:Intent?):Boolean { disconnect(); return false }
    override fun onDestroy() { disconnect(); super.onDestroy() }
    private fun disconnect() {
        if (listening) {
            unregisterReceiver(screen)
            listening=false
            rock.stopMonitoring=null
            contentResolver.unregisterContentObserver(input)
            rock.online=false
            rock.places.refresh()
            rock.reset()
            rock.log("Monitor disconnected")
        }
    }
}
