package com.rizz.rock

import android.content.Intent
import android.os.*
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

fun android.content.Context.biometry() = BiometricManager.from(this).canAuthenticate(BIOMETRIC_STRONG)
open class SecureActivity:FragmentActivity() {
    var message by mutableStateOf("")
    var busy by mutableStateOf(false)
    private var complete: ((Boolean,String)->Unit)?=null
    private var prompt: BiometricPrompt?=null
    private val credential=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        result(it.resultCode==RESULT_OK,"Device credential")
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    private fun result(success:Boolean, method:String) {
        val action=complete ?: return
        complete=null
        busy=false
        message=if(success) "" else method
        action(success && awake,method)
    }
    @Suppress("DEPRECATION")
    fun authenticate(title:String, strongOnly:Boolean=false, action:(Boolean,String)->Unit) {
        if (busy) return
        busy=true
        complete=action
        val modern=Build.VERSION.SDK_INT>=30
        fun legacy() {
            val i=keys.createConfirmDeviceCredentialIntent(title,"Confirm your screen lock")
            if (i!=null) credential.launch(i) else result(false,"Set up a secure screen lock first")
        }
        if (!modern && !strongOnly && biometry()!=0) { legacy();return }
        val types=if (modern && !strongOnly) BIOMETRIC_STRONG or DEVICE_CREDENTIAL else BIOMETRIC_STRONG
        if (BiometricManager.from(this).canAuthenticate(types)!=BiometricManager.BIOMETRIC_SUCCESS) {
            result(false,if(strongOnly) "Strong biometric unavailable" else "Set up a secure device lock")
            return
        }
        val callback=object:BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r:BiometricPrompt.AuthenticationResult) {
                result(true,if (r.authenticationType==BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC) "Biometric" else "Device authentication")
            }
            override fun onAuthenticationFailed() { message="Not recognized. Try again." }
            override fun onAuthenticationError(code:Int, text:CharSequence) {
                if (!modern && !strongOnly && code==BiometricPrompt.ERROR_NEGATIVE_BUTTON && complete!=null) legacy()
                else result(false,text.toString())
            }
        }
        val info=BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(types)
        if (!modern || strongOnly) info.setNegativeButtonText(if(strongOnly) "Cancel" else "Use screen lock")
        prompt=BiometricPrompt(this,mainExecutor,callback)
        runCatching { prompt?.authenticate(info.build()) }.onFailure { result(false,"Authentication unavailable") }
    }
    override fun onDestroy() {
        complete=null
        prompt?.cancelAuthentication()
        super.onDestroy()
    }
}

class Gate:SecureActivity() {
    private var token:Challenge?=null
    private var granted=false
    private var replacing=false
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val c=rock.engine.request
        if (c==null || c.id.toString()!=intent.getStringExtra("id")) { finish();return }
        token=c
        if(savedInstanceState!=null) rock.engine.resolve(c,false,"",0)
        val label=runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(c.app,0)).toString() }.getOrDefault(c.app)
        val strict=c.app in rock.data.strong
        fun finishCheck(ok:Boolean, method:String) {
            if (isDestroyed || isFinishing || replacing) return
            val grace=rock.data.apps[c.app]
            if (rock.engine.request!=c || grace==null || !awake || rock.broken || !rock.online) {
                outdated()
                return
            }
            granted=rock.engine.resolve(c,ok,method,grace)
            rock.log(if(granted) "Unlocked • $method" else "Authentication failed or cancelled",c.app)
            if (granted) finish()
        }
        fun unlock() {
            if (rock.engine.request!=c) { outdated();return }
            if (!busy && rock.engine.begin(c)) authenticate("Unlock $label",strict,::finishCheck)
        }
        setContent {
            BackHandler { exit() }
            MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xffb7d5ff),onPrimary=ink)) {
                Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xff172f58),Color(0xff080f20),Color(0xff050609)))).safeDrawingPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(28.dp), horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.Center) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.mark),null,Modifier.size(52.dp))
                        Text("rock",color=Color.White,fontSize=27.sp,fontWeight=FontWeight.Bold)
                    }
                    Spacer(Modifier.height(32.dp))
                    Surface(color=Color.White.copy(.1f),shape=RoundedCornerShape(24.dp),
                        border=BorderStroke(1.dp,Color.White.copy(.16f))) {
                        Box(Modifier.padding(18.dp)) { AppIcon(c.app) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(label,color=Color.White,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
                    Text(message.ifBlank { if(strict)"Strong biometric required" else "Verify to continue" },color=Color.LightGray,modifier=Modifier.padding(16.dp))
                    Button(::unlock,enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=54.dp)) { Text("Unlock") }
                    if (!strict && rock.data.hash.isNotEmpty()) {
                        var pin by remember { mutableStateOf("") }
                        Spacer(Modifier.height(14.dp))
                        PinField("rock PIN",pin){pin=it}
                        OutlinedButton({
                            if (rock.engine.request!=c) outdated()
                            else if (rock.engine.begin(c)) {
                                busy=true
                                val attempt=pin
                                pin=""
                                lifecycleScope.launch {
                                    val ok=rock.verify(attempt)
                                    busy=false
                                    message=if(rock.remaining()>0) "Wait ${rock.remaining()/1000+1} seconds" else "Incorrect PIN"
                                    finishCheck(ok,"rock PIN")
                                }
                            }
                        },enabled=Pin.valid(pin) && !busy) { Text("Verify PIN") }
                    }
                    TextButton({exit()}) { Text("Go home") }
                }
            }
        }
        if (savedInstanceState==null || savedInstanceState.getString("request")!=c.id.toString()) window.decorView.post { if (!isFinishing && awake) unlock() }
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("request",token?.id.toString())
        super.onSaveInstanceState(outState)
    }
    override fun onNewIntent(intent:Intent) {
        super.onNewIntent(intent)
        if (intent.getStringExtra("id")!=token?.id.toString()) { replacing=true;setIntent(intent);recreate() }
    }
    override fun onResume() {
        super.onResume()
        if (!replacing && !granted && !isFinishing && rock.engine.request!=token) outdated()
        else if (!replacing && !isFinishing) rock.visibleGate=token
    }
    override fun onStop() {
        if (rock.visibleGate==token) rock.visibleGate=null
        super.onStop()
    }
    private fun outdated() {
        // Only the explicit exit button/back gesture can launch Home.
        // A stale result can neither grant access nor close another task.
        if (rock.engine.request!=null && rock.engine.request!=token) {
            replacing=true
            setIntent(Intent(this,Gate::class.java).putExtra("id",rock.engine.request!!.id.toString()))
            recreate()
        } else {
            message="Session expired. Return home and reopen the app."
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
        label={ Text(label) },singleLine=true,visualTransformation=PasswordVisualTransformation(),
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),modifier=Modifier.fillMaxWidth())
}
