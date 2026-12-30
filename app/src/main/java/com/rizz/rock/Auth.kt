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
        if (c==null || c.id.toString()!=intent.getStringExtra("id")) { exit();return }
        token=c
        if(savedInstanceState!=null) rock.engine.resolve(c,false,"",0)
        val label=runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(c.app,0)).toString() }.getOrDefault(c.app)
        val strict=c.app in rock.data.strong
        fun finishCheck(ok:Boolean, method:String) {
            if (isDestroyed || isFinishing || replacing) return
            val grace=rock.data.apps[c.app]
            if (rock.engine.request!=c || grace==null || !awake || rock.broken || !rock.online) { exit();return }
            granted=rock.engine.resolve(c,ok,method,grace)
            rock.log(if(granted) "Unlocked • $method" else "Authentication failed or cancelled",c.app)
            if (granted) finishAndRemoveTask()
        }
        fun unlock() {
            if (rock.engine.request!=c) { exit();return }
            if (!busy && rock.engine.begin(c)) authenticate("Unlock $label",strict,::finishCheck)
        }
        setContent {
            BackHandler { exit() }
            MaterialTheme(colorScheme=darkColorScheme(primary=Color.White)) {
                Column(Modifier.fillMaxSize().background(Color(0xff08090b)).safeDrawingPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(28.dp), horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.Center) {
                    Image(painterResource(R.drawable.mark),"ROCK",Modifier.size(96.dp))
                    AppIcon(c.app)
                    Text(label,color=Color.White,style=MaterialTheme.typography.headlineLarge)
                    Text(message.ifBlank { "Protected by ROCK" },color=Color.LightGray,modifier=Modifier.padding(16.dp))
                    Button(::unlock,enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Unlock") }
                    if (!strict && rock.data.hash.isNotEmpty()) {
                        var pin by remember { mutableStateOf("") }
                        PinField("ROCK PIN",pin){pin=it}
                        OutlinedButton({
                            if (rock.engine.request!=c) exit()
                            else if (rock.engine.begin(c)) {
                                busy=true
                                val attempt=pin
                                pin=""
                                lifecycleScope.launch {
                                    val ok=rock.verify(attempt)
                                    busy=false
                                    message=if(rock.remaining()>0) "Wait ${rock.remaining()/1000+1} seconds" else "Incorrect PIN"
                                    finishCheck(ok,"ROCK PIN")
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
        if (!replacing && !granted && !isFinishing && rock.engine.request!=token) exit()
    }
    private fun exit() {
        if (rock.engine.request==token) {
            rock.log("Cancelled",token?.app.orEmpty())
            rock.reset()
        }
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishAndRemoveTask()
    }
}

@Composable fun PinField(label:String,value:String,change:(String)->Unit) {
    OutlinedTextField(value,{ if(it.length<=16 && it.all { ch -> ch in '0'..'9' }) change(it) },
        label={ Text(label) },singleLine=true,visualTransformation=PasswordVisualTransformation(),
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),modifier=Modifier.fillMaxWidth())
}
