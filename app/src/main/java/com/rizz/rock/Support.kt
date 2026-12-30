package com.rizz.rock

import android.content.*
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
    Text("Support rock",style=MaterialTheme.typography.headlineMedium)
    Text("A one-time tip for development. Every feature stays free.")
    Choices(options.map {"₹$it"},options.indexOf(amount)){amount=options[it]}
    OutlinedTextField(amount,{if(it.length<=5 && it.all { ch->ch in '0'..'9' }) amount=it},
        label={Text("Amount in rupees")},prefix={Text("₹ ")},singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
    Line(recipient,"Tap to copy UPI ID") {
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("UPI ID",recipient))
        notice="UPI ID copied"
    }
    Button({review=true},enabled=rupees in 1..10000,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {
        Text(if(rupees in 1..10000)"Review ₹$rupees tip" else "Enter ₹1 to ₹10,000")
    }
    Text("Check the recipient in your UPI app. rock never asks for a UPI PIN or confirms payment status.",style=MaterialTheme.typography.bodyMedium)
    if(notice.isNotEmpty()) Text(notice)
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
