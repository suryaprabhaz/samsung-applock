package com.rizz.rock

import android.content.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

const val feedbackAddress="suryaprabhas83@gmail.com"
const val recipient="rizzzuu@ybl"

fun paymentRequest(rupees:Int):Uri {
    require(rupees in 1..10000)
    return Uri.Builder().scheme("upi").authority("pay")
        .appendQueryParameter("pa",recipient).appendQueryParameter("pn","Surya Prabhas")
        .appendQueryParameter("am","$rupees.00").appendQueryParameter("cu","INR")
        .appendQueryParameter("tn","Support rock").build()
}

@Composable fun Support() {
    val context=LocalContext.current
    var amount by remember {mutableStateOf("100")}
    var review by remember {mutableStateOf(false)}
    var notice by remember {mutableStateOf("")}
    val rupees=amount.toIntOrNull() ?: 0
    val options=listOf("50","100","250","500")
    val float by rememberInfiniteTransition(label="heart").animateFloat(.96f,1.06f,
        infiniteRepeatable(tween(1150,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="pulse")
    var custom by remember {mutableStateOf(false)}
    Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(13.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(
            listOf(Color(0xff081326),Color(0xff0e2449),Color(0xff15203c)))),contentAlignment=Alignment.Center){
            Box(Modifier.size(190.dp).background(Brush.radialGradient(listOf(Blue.copy(.48f),Color.Transparent))))
            Column(Modifier.padding(21.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Box(Modifier.graphicsLayer{scaleX=float;scaleY=float}) {Symbol(R.drawable.ic_heart,size=47,tint=Color(0xff83cbff))}
                Text("Keep rock free",color=Color.White,style=MaterialTheme.typography.headlineMedium)
                Text("Your tip helps fund testing on more phones. All features stay free for everyone.",color=Color(0xffcfdef7),
                    textAlign=TextAlign.Center,style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(top=8.dp))
            }
        }
        Panel {
            Caption("One-time tip")
            Segments(options.map {"₹$it"},if(custom)-1 else options.indexOf(amount)){amount=options[it];custom=false}
            TextButton({custom=!custom;if(custom) amount="" else amount="100"}){
                Text(if(custom)"Use preset amount" else "Choose another amount")
            }
            AnimatedVisibility(custom) {
                OutlinedTextField(amount,{if(it.length<=5 && it.all { ch->ch in '0'..'9' }) amount=it},
                    label={Text("Amount in rupees")},prefix={Text("₹ ")},singleLine=true,
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
            }
            HorizontalDivider(color=tone.outlineVariant)
            Line("Surya Prabhas","$recipient  •  Copy UPI ID") {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("UPI ID",recipient))
                notice="UPI ID copied"
            }
        }
        Button({review=true},enabled=rupees in 1..10000,modifier=Modifier.fillMaxWidth().heightIn(min=55.dp)) {
            AnimatedContent(rupees,label="amount") {value->Text(if(value in 1..10000)"Review ₹$value tip" else "Enter ₹1 to ₹10,000",fontWeight=FontWeight.Bold)}
        }
        Text("Check the recipient in your UPI app. rock never asks for a UPI PIN and cannot verify payments.",
            style=MaterialTheme.typography.bodyMedium,textAlign=TextAlign.Center,color=tone.onSurfaceVariant)
        if(notice.isNotEmpty()) Text(notice)
    }
    if(review) AlertDialog(onDismissRequest={review=false},title={Text("Send ₹$rupees?")},
        text={Text("Surya Prabhas\n$recipient\n\nOnly authorize the payment if the name and address match in your UPI app.")},
        confirmButton={TextButton({
            review=false
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW,paymentRequest(rupees)))
            } catch(_:ActivityNotFoundException) {
                notice="No compatible app found. Copy the ID and pay manually in your UPI app."
            } catch(_:SecurityException) { notice="Android blocked this request." }
        }) {Text("Open UPI app")}},
        dismissButton={TextButton({review=false}){Text("Cancel")}})
}
