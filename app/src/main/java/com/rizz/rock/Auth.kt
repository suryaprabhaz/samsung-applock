package com.rizz.rock

import android.content.Intent
import android.os.*
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.*
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AuthMode(val label:String,val detail:String,val biometric:Int) {
    STANDARD("Standard","Strong biometric, screen lock or your enabled ROCK PIN",BIOMETRIC_STRONG),
    STRONG("Strong biometrics only","Class 3 biometrics. No screen lock or PIN fallback.",BIOMETRIC_STRONG),
    FACE("Face or fingerprint","Allows less secure Class 2 biometrics. Android chooses available methods. No PIN fallback.",BIOMETRIC_WEAK);

    val fallback get()=this==STANDARD
    fun authenticators(modern:Boolean)=if(modern && fallback) biometric or DEVICE_CREDENTIAL else biometric
}

fun android.content.Context.biometry(mode:AuthMode=AuthMode.STANDARD) =
    BiometricManager.from(this).canAuthenticate(mode.biometric)
open class SecureActivity:FragmentActivity() {
    var message by mutableStateOf("")
    var busy by mutableStateOf(false)
    private var complete: ((Boolean,String)->Unit)?=null
    private var prompt: BiometricPrompt?=null
    protected var detectedAt:Long?=null
    private var generation=0L
    private var credentialAttempt:Long?=null
    protected val confirmingCredential get()=credentialAttempt!=null
    private var epoch=0L
    private var deadline=0L
    private val timeout=Runnable {
        if(complete!=null) {
            result(false,"Authentication expired. Try again.")
            prompt?.cancelAuthentication()
        }
    }
    private val credential=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val attempt=credentialAttempt
        credentialAttempt=null
        if(attempt==generation) result(it.resultCode==RESULT_OK,"Device credential")
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.decorView.filterTouchesWhenObscured=true
    }
    private fun result(success:Boolean, method:String) {
        val action=complete ?: return
        complete=null
        generation++
        window.decorView.removeCallbacks(timeout)
        busy=false
        val verified=success && epoch==rock.managementEpoch && awake && keys.isDeviceSecure && SystemClock.elapsedRealtime()<deadline &&
            !isFinishing && !isDestroyed && !rock.broken
        message=when { verified->""; success->"Authentication expired"; else->method }
        action(verified,method)
    }
    @Suppress("DEPRECATION")
    fun authenticate(title:String, mode:AuthMode=AuthMode.STANDARD, action:(Boolean,String)->Unit) {
        if (busy) return
        busy=true
        complete=action
        val attempt=++generation
        epoch=rock.managementEpoch
        deadline=SystemClock.elapsedRealtime()+90_000L
        window.decorView.postDelayed(timeout,90_000L)
        val modern=Build.VERSION.SDK_INT>=30
        fun legacy() {
            val i=keys.createConfirmDeviceCredentialIntent(title,"Confirm your screen lock")
            if(i==null || credentialAttempt!=null) { result(false,"Device credential unavailable");return }
            credentialAttempt=attempt
            try { credential.launch(i) } catch(_:RuntimeException) {
                credentialAttempt=null
                result(false,"Device credential unavailable")
            }
        }
        if (!modern && biometry(mode)!=BiometricManager.BIOMETRIC_SUCCESS) {
            if(!mode.fallback) result(false,"Biometric unavailable") else legacy()
            return
        }
        val types=mode.authenticators(modern)
        val callback=object:BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r:BiometricPrompt.AuthenticationResult) {
                if(attempt!=generation) return
                result(true,if (r.authenticationType==BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC) "Biometric" else "Device authentication")
            }
            override fun onAuthenticationFailed() { if(attempt==generation) message="Not recognized. Try again." }
            override fun onAuthenticationError(code:Int, text:CharSequence) {
                if(attempt!=generation) return
                if (!modern && mode.fallback && code==BiometricPrompt.ERROR_NEGATIVE_BUTTON && complete!=null) legacy()
                else result(false,text.toString())
            }
        }
        val info=BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(types)
        if(mode==AuthMode.FACE) info.setConfirmationRequired(true)
        if (!modern || !mode.fallback) info.setNegativeButtonText(if(!mode.fallback) "Cancel" else "Use screen lock")
        runCatching {
            prompt=BiometricPrompt(this,mainExecutor,callback)
            prompt!!.authenticate(info.build())
            if(BuildConfig.DEBUG) detectedAt?.let {
                android.util.Log.d("RockTiming","detection to biometric request: ${SystemClock.elapsedRealtime()-it} ms")
                detectedAt=null
            }
        }.onFailure { result(false,"Authentication unavailable") }
    }
    override fun onStop() {
        // Android 10 uses a separate system Activity for credential fallback.
        if(complete!=null && credentialAttempt==null) {
            result(false,"Authentication interrupted")
            prompt?.cancelAuthentication()
        }
        super.onStop()
    }
    override fun onDestroy() {
        generation++
        window.decorView.removeCallbacks(timeout)
        complete=null
        prompt?.cancelAuthentication()
        super.onDestroy()
    }
}

class Gate:SecureActivity() {
    private var token:Challenge?=null
    private var granted=false
    private var replacing=false
    private var pinJob:kotlinx.coroutines.Job?=null
    private var installCover:(()->Unit)?=null
    private var initialPrompt:(()->Unit)?=null
    private val showControls=Runnable {
        if(!busy && !replacing && !granted && !isFinishing && !isDestroyed &&
            lifecycle.currentState==androidx.lifecycle.Lifecycle.State.RESUMED) {
            installCover?.invoke()
            installCover=null
        }
    }
    private fun scheduleControls() {
        window.decorView.removeCallbacks(showControls)
        if(installCover!=null && !busy) window.decorView.postDelayed(showControls,120)
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val c=rock.engine.request
        if (c==null || c.id.toString()!=intent.getStringExtra("id")) { finish();return }
        token=c
        onBackPressedDispatcher.addCallback(this) { exit() }
        if(savedInstanceState!=null) rock.engine.resolve(c,false,"",0)
        var label by mutableStateOf(rock.labels.get(c.app) ?: c.app)
        if(label==c.app) lifecycleScope.launch(Dispatchers.Main) {
            label=withContext(Dispatchers.IO) { rock.loadLabel(c.app) }
        }
        val mode=rock.data.mode(c.app)
        fun finishCheck(ok:Boolean, method:String) {
            if (isDestroyed || isFinishing || replacing) return
            val grace=rock.data.apps[c.app]
            if (rock.engine.request!=c || grace==null || rock.data.mode(c.app)!=mode || !awake || rock.broken || !rock.online) {
                outdated()
                return
            }
            granted=rock.engine.resolve(c,ok,method,grace)
            rock.log(if(granted) "Unlocked • $method" else "Authentication failed or cancelled",c.app)
            if (granted) finish() else scheduleControls()
        }
        fun unlock() {
            if (rock.engine.request!=c) { outdated();return }
            if (!busy && rock.engine.begin(c)) authenticate("Unlock $label",mode,::finishCheck)
        }
        installCover={ setContent {
            RockTheme {
                val pinAllowed=mode.fallback && !rock.readOnly && rock.data.hash.isNotEmpty()
                GateContent(c.app,label,message,busy,pinAllowed,::unlock,::exit) { attempt ->
                    if (rock.engine.request!=c) outdated()
                    else if(!busy && rock.engine.begin(c)) {
                        busy=true
                        pinJob=lifecycleScope.launch {
                            val ok=rock.verify(attempt)
                            if(rock.visibleGate!=c || replacing || isFinishing) return@launch
                            busy=false
                            message=if(rock.remaining()>0) "Wait ${rock.remaining()/1000+1} seconds" else "Incorrect PIN"
                            finishCheck(ok,"rock PIN")
                        }
                    }
                }
            }
        } }
        if (savedInstanceState==null || savedInstanceState.getString("request")!=c.id.toString()) initialPrompt={
            detectedAt=c.detected
            unlock()
            detectedAt=null
        }
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("request",token?.id.toString())
        super.onSaveInstanceState(outState)
    }
    override fun onNewIntent(intent:Intent) {
        super.onNewIntent(intent)
        val current=rock.engine.request ?: return
        if(intent.getStringExtra("id")!=current.id.toString()) return
        if (current!=token) {
            setIntent(intent)
            if(!replacing) { replacing=true;recreate() }
        }
    }
    override fun onTopResumedActivityChanged(isTopResumedActivity:Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        if(isTopResumedActivity && token==rock.engine.request) rock.topGate=token
        else if(rock.topGate==token) rock.topGate=null
    }
    override fun onPause() {
        if(rock.topGate==token) rock.topGate=null
        super.onPause()
    }
    override fun onResume() {
        super.onResume()
        if (!replacing && !granted && !isFinishing && rock.engine.request!=token) outdated()
        else if (!replacing && !isFinishing) {
            rock.visibleGate=token
            token?.let { rock.onCoverShown?.invoke(it) }
            val start=initialPrompt
            if(awake) {
                initialPrompt=null
                start?.invoke()
            }
            // The opaque, secure window and system prompt protect the target.
            // Build PIN/retry controls only when Android yields the screen.
            if(installCover!=null) {
                setContentView(android.widget.TextView(this).apply {
                    text="ROCK  •  Locked"
                    gravity=android.view.Gravity.CENTER
                    textSize=20f
                    setTextColor(android.graphics.Color.WHITE)
                })
                scheduleControls()
            }
        }
    }
    override fun onStop() {
        window.decorView.removeCallbacks(showControls)
        if(pinJob?.isActive==true) {
            pinJob?.cancel()
            token?.let { rock.engine.resolve(it,false,"",0) }
            busy=false
            message="Authentication interrupted. Try again."
        }
        if(BuildConfig.DEBUG) android.util.Log.d("RockTiming","cover stopped replacing=$replacing finishing=$isFinishing")
        val wasVisible=rock.visibleGate==token
        if(wasVisible) rock.visibleGate=null
        super.onStop()
        if(wasVisible && !replacing && !isChangingConfigurations && !confirmingCredential && !isFinishing)
            token?.let { rock.onCoverStopped?.invoke(it) }
    }
    private fun outdated() {
        // Only the explicit exit button/back gesture can launch Home.
        // A stale result can neither grant access nor close another task.
        if (rock.engine.request!=null && rock.engine.request!=token) {
            // The monitor owns the new challenge. Never adopt its identity
            // from a stopped activity or its saved state.
            replacing=true
            finish()
        } else {
            message="Session expired. Return home and reopen the app."
            scheduleControls()
        }
    }
    private fun exit() {
        if (rock.engine.request==token) {
            rock.log("Cancelled",token?.app.orEmpty())
            rock.reset()
        }
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}

@Composable fun PinField(label:String,value:String,change:(String)->Unit) {
    OutlinedTextField(value,{ if(it.length<=16 && it.all { ch -> ch in '0'..'9' }) change(it) },
        label={ Text(label) },visualTransformation=PasswordVisualTransformation(),singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),modifier=Modifier.fillMaxWidth())
}


@Composable private fun GateContent(app:String,label:String,message:String,busy:Boolean,pinAllowed:Boolean,
    unlock:()->Unit,exit:()->Unit,submit:(String)->Unit) {
    var pin by remember {mutableStateOf("")}
    val haptic=androidx.compose.ui.platform.LocalHapticFeedback.current
    val shake=remember {Animatable(0f)}
    LaunchedEffect(message,busy) {
        if(!busy && (message.startsWith("Incorrect") || message.startsWith("Wait"))) {
            shake.animateTo(0f,keyframes {durationMillis=330;0f at 0;-9f at 55;9f at 110;-6f at 165;6f at 220})
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        LockBackdrop()
        val keySize=minOf(maxHeight*.085f,(maxWidth-72.dp)/3).coerceIn(48.dp,71.dp)
        val gap=((maxWidth-48.dp-keySize*3)/2).coerceIn(0.dp,21.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=18.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Image(painterResource(R.drawable.mark),null,Modifier.size(if(pinAllowed)76.dp else 114.dp))
            Text("$label is locked",style=MaterialTheme.typography.headlineSmall,textAlign=TextAlign.Center)
            Text(message.ifBlank {if(pinAllowed) "Use your rock PIN or verify with Android" else "Protected by rock"},
                color=Muted,textAlign=TextAlign.Center,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(8.dp).semantics { liveRegion=LiveRegionMode.Polite })
            if(pinAllowed) {
                Row(Modifier.height(44.dp).graphicsLayer { translationX=shake.value.dp.toPx() }.semantics {contentDescription="${pin.length} digits entered"},
                    horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically) {
                    repeat(maxOf(6,pin.length)){i->
                        val radius by animateFloatAsState(if(i<pin.length)10f else 7f,label="digit")
                        Box(Modifier.size(radius.dp).background(if(i<pin.length)Color.White else Color.White.copy(.24f),CircleShape))
                    }
                }
                listOf("123","456","789","<0✓").forEach {row->
                    Row(Modifier.padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(gap)) {
                        row.forEach { key->
                            val disabled=busy || key=='✓' && !Pin.valid(pin) || key=='<' && pin.isEmpty()
                            val text=if(key=='<')"⌫" else key.toString()
                            Box(Modifier.size(keySize).clip(CircleShape)
                                .background(if(key=='✓' && !disabled)Blue else Color.White.copy(.105f))
                                .border(1.dp,Color.White.copy(.16f),CircleShape)
                                .semantics { if(key=='<')contentDescription="Delete digit" else if(key=='✓')contentDescription="Verify PIN" }
                                .clickable(enabled=!disabled,role=Role.Button) {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    when(key) {
                                        '<' -> pin=pin.dropLast(1)
                                        '✓' -> {val value=pin;pin="";submit(value)}
                                        else -> if(pin.length<16) pin+=key
                                    }
                                },contentAlignment=Alignment.Center) {
                                Text(text,fontSize=25.sp,color=Color.White.copy(if(disabled).36f else 1f))
                            }
                        }
                    }
                }
            } else AppIcon(app)
            Spacer(Modifier.height(20.dp))
            TextButton(unlock,enabled=!busy) { Text("Use Android unlock",color=Color(0xff93caff)) }
            TextButton(exit) {Text("Go home",color=Color.White)}
        }
    }
}
