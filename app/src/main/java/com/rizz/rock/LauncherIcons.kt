package com.rizz.rock

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PackageManager.*
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private val icons=linkedMapOf("Graphite" to R.drawable.lock_ground,"Lagoon" to R.drawable.ground_lagoon,"Iris" to R.drawable.ground_iris)

private fun Context.alias(name:String)=ComponentName(this,"$packageName.$name")
private fun Context.isActive(name:String)=when(packageManager.getComponentEnabledSetting(alias(name))) {
    COMPONENT_ENABLED_STATE_DEFAULT -> name=="Graphite"
    COMPONENT_ENABLED_STATE_ENABLED -> true
    else -> false
}

internal fun Context.chooseIcon(name:String) {
    require(name in icons)
    // Enable first on older Android. A failed change must never hide every launcher.
    val changes=(listOf(name)+(icons.keys-name)).map { alias(it) to
        if(it==name) COMPONENT_ENABLED_STATE_ENABLED else COMPONENT_ENABLED_STATE_DISABLED }
    if(Build.VERSION.SDK_INT>=33) {
        packageManager.setComponentEnabledSettings(changes.map { (alias,state) ->
            PackageManager.ComponentEnabledSetting(alias,state,DONT_KILL_APP)
        })
    } else {
        changes.forEach { (alias,state) -> packageManager.setComponentEnabledSetting(alias,state,DONT_KILL_APP) }
    }
}

@Composable fun LauncherIcons() {
    val context=LocalContext.current
    var selected by remember {mutableStateOf(icons.keys.firstOrNull { context.isActive(it) })}
    var failed by remember {mutableStateOf(false)}
    Caption("rock launcher icon")
    icons.forEach { (name,drawable) ->
        Row(Modifier.fillMaxWidth().selectable(selected==name,role=Role.RadioButton) {
            failed=runCatching { context.chooseIcon(name); selected=name }.isFailure
        }.padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(15.dp))) {
                Image(painterResource(drawable),null,Modifier.fillMaxSize())
                Image(painterResource(R.drawable.mark),null,Modifier.fillMaxSize())
            }
            Text(name,Modifier.weight(1f))
            RadioButton(selected==name,null)
        }
    }
    Text(if(failed)"Android couldn’t update the launcher." else
        "Launchers may take a moment to refresh. You may need to add your home screen shortcut again.",
        style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant)
}
