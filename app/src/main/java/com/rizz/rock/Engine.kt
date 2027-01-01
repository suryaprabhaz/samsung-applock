package com.rizz.rock

import java.util.UUID

data class Challenge(val app: String, val epoch: Long, val id: UUID = UUID.randomUUID(), val detected: Long = 0)
data class Grant(val challenge: Challenge, val method: String, val at: Long, val grace: Int, val expires: Long = Long.MAX_VALUE)
enum class Phase { IDLE, COVER, VERIFY, RETRY, OPEN }

// Single writer on the main looper. Grace is measured from departure, in seconds.
class Engine(private val trusted: () -> Boolean = { false }, private val now: () -> Long) {
    private var deadline=0L
    private var epoch = 0L
    private var front: String? = null
    private val grants = mutableMapOf<String, Grant>()
    var request: Challenge? = null
        private set
    var phase = Phase.IDLE
        private set

    fun settled(app:String,guarded:Boolean)=front==app && (if(guarded) phase==Phase.OPEN else phase==Phase.IDLE)

    // True when a window/package transition is purely a same-task presentation
    // change. It must never mutate session state or create a replacement challenge.
    fun sameProtectedTask(app:String)=front==app && request?.app==app

    fun observe(app: String, guarded: Boolean): Challenge? {
        val time = now()
        if (front != app) {
            val old = front
            if (grants.isNotEmpty() && !trusted()) grants.clear()
            old?.let { grants[it] }?.let {
                if (it.grace >= 0) grants[it.challenge.app] = it.copy(expires = time + it.grace * 1000L + 500)
            }
            front = app
            request = null
            phase = Phase.IDLE
        }
        grants.entries.removeAll { it.value.expires <= time }
        if (!guarded) {
            grants.remove(app)
            request = null
            phase = Phase.IDLE
            return null
        }
        grants[app]?.let {
            grants[app] = it.copy(expires = Long.MAX_VALUE)
            phase = Phase.OPEN
            return null
        }
        if (request != null) return null
        return Challenge(app, epoch, detected = time).also { request = it; phase = Phase.COVER }
    }

    fun begin(c: Challenge): Boolean {
        if (request != c || (phase!=Phase.COVER && phase!=Phase.RETRY)) return false
        deadline=now()+90_000L
        phase = Phase.VERIFY
        return true
    }
    fun resolve(c: Challenge, ok: Boolean, method: String, grace: Int): Boolean {
        if (c != request || phase != Phase.VERIFY || c.epoch != epoch || front != c.app) return false
        if (!ok || now()>=deadline) { phase = Phase.RETRY; return false }
        grants[c.app] = Grant(c, method, now(), grace)
        request = null
        phase = Phase.OPEN
        return true
    }
    fun revokeBackground() { grants.keys.removeAll { it != front } }
    fun forget(app:String) {
        grants.remove(app)
        if(front==app) {
            front=null
            request=null
            phase=Phase.IDLE
        }
    }
    fun clear() {
        epoch++
        front = null
        request = null
        grants.clear()
        phase = Phase.IDLE
    }
}

// Ignore transient platform windows. Never classify a real protected package
// as transient just because its name contains a keyboard or security keyword.
internal fun relockLabel(seconds:Int,trusted:Boolean):String=when {
    !trusted -> "Immediately on leaving"
    seconds<0 -> "Until screen off"
    seconds==0 -> "0.5 seconds after leaving"
    else -> "${policies[seconds]} + 0.5 seconds"
}

object WindowPolicy {
    private val overview=setOf("RecentsActivity","OverviewActivity")
    private val transient = setOf(
        "android", "com.android.systemui", "com.samsung.android.biometrics.app.setting",
        "com.samsung.android.biometrics", "com.samsung.android.authfw",
        "com.android.permissioncontroller", "com.google.android.permissioncontroller"
    )
    fun pane(window:String,changes:Int)=changes!=0 || window.startsWith("android.widget.") ||
        window.startsWith("android.view.") || window.startsWith("androidx.appcompat.app.AlertDialog") ||
        window.startsWith("com.google.android.material.bottomsheet.BottomSheetDialog") || window.startsWith("android.app.Dialog") ||
        window.startsWith("android.app.AlertDialog") || window.startsWith("android.inputmethodservice.")

    fun ignore(app:String, keyboard:String?, host:String, phase:Phase, window:String):Boolean =
        app == host || (app in transient && !(app=="com.android.systemui" &&
            window.substringAfterLast('.') in overview)) || app == keyboard ||
            (app=="com.android.settings" && phase==Phase.VERIFY &&
                (window.contains("Confirm",true) || window.contains("Credential",true)))
}

object Pin {
    fun valid(pin: String) = pin.matches(Regex("[0-9]{6,16}"))
    fun delay(failures: Int): Long = if (failures < 3) 0 else 5000L shl (failures - 3).coerceAtMost(7)
    fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = javax.crypto.spec.PBEKeySpec(pin.toCharArray(), salt, 600000, 256)
        return try { javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
}

// A Gate may resume after another launch has already displaced its task.
// A delayed stop cannot bring a stale app back over Home or a newer challenge.
internal class CoverHandoff {
    private var pending:Challenge?=null
    private var recovered:Challenge?=null
    fun observe(request:Challenge?,visible:Challenge?) {
        pending=request?.takeIf { it==visible }
    }
    fun shown() { pending=null }
    fun stopped(token:Challenge,request:Challenge?,age:Long=Long.MAX_VALUE):Boolean {
        val appearedAgain=token==pending
        if(appearedAgain) pending=null
        if(request!=token) return false
        // A launch immediately followed by stop may have received no second
        // accessibility event. Only one speculative recovery per challenge.
        if(!appearedAgain && (age !in 0..1500L || recovered==token)) return false
        recovered=token
        return true
    }
}
