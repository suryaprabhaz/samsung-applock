package com.rizz.rock

import android.content.*
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.content.edit

const val feedbackAddress="suryaprabhas83@gmail.com"
const val recipient="rizzzuu@ybl"

fun paymentRequest(rupees:Int?=null):Uri {
    require(rupees==null || rupees in 1..10000)
    return Uri.Builder().scheme("upi").authority("pay")
        .appendQueryParameter("pa",recipient).appendQueryParameter("pn","Surya Prabhas")
        .apply { if(rupees!=null) appendQueryParameter("am","$rupees.00") }.appendQueryParameter("cu","INR")
        .appendQueryParameter("tn","Support rock").build()
}


class Donation {
    var amount by mutableStateOf("100")
    var custom by mutableStateOf(false)
    var notice by mutableStateOf("")
    var awaiting by mutableStateOf(false)
    fun open(rupees:Int?,launch:(Uri)->Unit) {
        if(awaiting) return
        awaiting=true
        notice="Check your UPI app for confirmation."
        try { launch(paymentRequest(rupees)) }
        catch(_:RuntimeException) {
            awaiting=false
            notice="Couldn’t open UPI. Copy the address or scan the QR code."
        }
    }
    fun returned(cancelled:Boolean, response:String?) {
        val status=response.orEmpty().split('&').firstOrNull { it.startsWith("status=",true) }
            ?.substringAfter('=')?.uppercase()
        notice=when {
            status=="FAILURE" || status=="FAILED" -> "The UPI app reported a failure. Check your bank before trying again."
            cancelled && status.isNullOrEmpty() -> "Payment closed without confirmation. Check your UPI history before retrying."
            else -> "Payment unverified. Check the final status in your UPI app before sending another tip."
        }
        awaiting=true
    }
}

@Composable fun Support(state:Donation,launch:(Uri)->Unit) {
    val context=LocalContext.current
    var review by remember {mutableStateOf(false)}
    var copied by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf("")}
    val rupees=state.amount.toIntOrNull() ?: 0
    val options=listOf("50","100","250","500")
    val github="https://github.com/suryaprabhaz"
    fun external(intent:Intent) {
        try { context.startActivity(intent) }
        catch(_:RuntimeException) { error="No app available to open this link." }
    }
    Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("support rock",style=MaterialTheme.typography.headlineLarge)
            Text("Share rock with friends, explore my work on GitHub or leave a one-time tip.",color=tone.onSurfaceVariant)
        }
        Panel {
            Column(Modifier.fillMaxWidth().padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    Symbol(R.drawable.ic_qr,size=18,tint=tone.onSurfaceVariant)
                    Text("Tap or scan to support",style=MaterialTheme.typography.titleMedium,color=tone.onSurfaceVariant)
                }
                Image(painterResource(R.drawable.support_qr),"UPI QR for Surya Prabhas, $recipient. Choose the amount in your payment app.",
                    Modifier.widthIn(max=174.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(19.dp))
                        .clickable(enabled=!state.awaiting,role=androidx.compose.ui.semantics.Role.Button,
                            onClickLabel="Open UPI app and choose an amount") { state.open(null,launch) })
                Row(Modifier.clip(CircleShape).background(tone.surfaceVariant).clickable {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("UPI ID",recipient))
                    copied=true
                }.heightIn(min=48.dp).padding(horizontal=15.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    Text(recipient,style=MaterialTheme.typography.bodyMedium)
                    Symbol(R.drawable.ic_copy,size=16,tint=tone.primary)
                    Text(if(copied)"Copied" else "Copy",color=tone.primary,style=MaterialTheme.typography.labelMedium)
                }
                if(state.notice.isNotBlank()) Text(state.notice,style=MaterialTheme.typography.bodyMedium)
                if(state.awaiting) {
                    OutlinedButton({state.awaiting=false;state.notice=""}) { Text("I’ve checked my UPI history") }
                } else {
                    Button({review=true},modifier=Modifier.fillMaxWidth().heightIn(min=54.dp)) {
                        Symbol(R.drawable.ic_external,size=19)
                        Spacer(Modifier.width(9.dp))
                        Text("Open UPI App",style=MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Symbol(R.drawable.ic_share)
                Line("Share rock with friends"){
                    external(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type="text/plain"
                        putExtra(Intent.EXTRA_TEXT,"rock • app lock for Android\n$github/samsung-applock")
                    },"Share rock"))
                }
            }
            HorizontalDivider(Modifier.padding(start=34.dp),color=tone.outlineVariant)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Symbol(R.drawable.ic_github)
                Line("Visit my GitHub","More projects by Surya"){external(Intent(Intent.ACTION_VIEW,github.toUri()))}
            }
            if(error.isNotEmpty()) Text(error)
        }
        Text("ROCK is built to remain useful without advertisements. If you find it valuable, your voluntary support helps us maintain and improve it.",
            style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant)
        Text("Tips fund development, security improvements, compatibility tests, maintenance and project infrastructure. Confirm Surya Prabhas and $recipient in UPI. rock never asks for your UPI PIN or verifies settlement.",
            style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant)
    }
    if(review) AlertDialog(onDismissRequest={review=false},title={Text("One-time UPI tip")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("Surya Prabhas\n$recipient")
                Choices(options.map {"₹$it"},if(state.custom)-1 else options.indexOf(state.amount)){
                    state.amount=options[it];state.custom=false
                }
                TextButton({state.custom=!state.custom;state.amount=if(state.custom)"" else "100"}) {
                    Text(if(state.custom)"Use preset" else "Choose another amount")
                }
                AnimatedVisibility(state.custom) {
                    OutlinedTextField(state.amount,{if(it.length<=5 && it.all { ch->ch in '0'..'9' }) state.amount=it},
                        label={Text("₹1 to ₹10,000")},singleLine=true,
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
                }
                Text("Confirm the name, UPI ID and amount in your payment app.")
            }
        },
        confirmButton={TextButton({
            if(!state.awaiting) {
                review=false
                state.open(rupees,launch)
            }
        },enabled=rupees in 1..10000 && !state.awaiting) {Text("Continue • ₹$rupees")}},
        dismissButton={TextButton({review=false}){Text("Cancel")}})
}

private const val unavailable="Thank you for supporting ROCK. No advertisement is available right now. Please try again later."

// A future provider must supply only consented inventory and call onShown on actual presentation.
class DailySupport(private val load:()->Long, private val save:(Long)->Unit, private val now:()->Long) {
    private var pending=false
    fun request(show:((onShown:()->Unit,onClosed:()->Unit)->Unit)?):String {
        val previous=load()
        val time=now()
        if(pending || previous>0 && (time<=previous || time-previous<86_400_000L))
            return "The daily limit has been reached."
        if(show==null) return unavailable
        pending=true
        var closed=false
        var recorded=false
        show({
            if(!closed && !recorded) {
                recorded=true
                save(now())
            }
        },{
            if(!closed) pending=false
            closed=true
        })
        return ""
    }
}

@Composable fun VoluntaryAd() {
    var notice by remember {mutableStateOf("")}
    val context=LocalContext.current
    val limit=remember {
        val prefs=context.getSharedPreferences("support",Context.MODE_PRIVATE)
        DailySupport({prefs.getLong("shown",0L)},{time->prefs.edit { putLong("shown",time) }},System::currentTimeMillis)
    }
    Panel {
        Caption("Optional support")
        Text("No ad provider is connected in this version. All features are free.",style=MaterialTheme.typography.bodyMedium)
        TextButton({notice=limit.request(null)},Modifier.fillMaxWidth()) { Text("PLAY AD") }
        if(notice.isNotBlank()) Text(notice,
            style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant)
    }
}
