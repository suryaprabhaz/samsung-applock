package com.rizz.rock

import android.app.Application
import android.content.*
import android.content.pm.ApplicationInfo
import androidx.core.net.toUri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.*
import kotlinx.coroutines.*

data class Entry(val id:String,val label:String,val system:Boolean,val installed:Long)
class Catalog(app:Application):AndroidViewModel(app) {
    var entries by mutableStateOf<List<Entry>?>(null)
    var error by mutableStateOf(false)
    private var scan:Job?=null
    fun refresh() {
        if(scan?.isActive==true) return
        val config=getApplication<Application>().rock.data
        scan=viewModelScope.launch {
        error=false
        val pm=getApplication<Application>().packageManager
        entries=withContext(Dispatchers.IO) {
            runCatching {
                val excluded=listOf(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    Intent(Intent.ACTION_DIAL,"tel:".toUri()),Intent(android.provider.Settings.ACTION_SETTINGS))
                    .flatMap { intent -> pm.queryIntentActivities(intent,0).map { it.activityInfo.packageName } }.toSet()
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
                    .map { it.activityInfo.applicationInfo }.distinctBy { it.packageName }
                    .filter { a -> val p=a.packageName
                        p !in excluded && p!=getApplication<Application>().packageName && p!="android" &&
                        listOf("systemui","permissioncontroller","emergency","incallui","biometric","packageinstaller","dialer","safetyhub","setupwizard","keyguard").none { p.contains(it) }
                    }.map { Entry(it.packageName,it.loadLabel(pm).toString(),it.flags and ApplicationInfo.FLAG_SYSTEM!=0,
                        runCatching {pm.getPackageInfo(it.packageName,0).firstInstallTime}.getOrDefault(0)) }
                    .let { prioritize(it,config.apps.keys,config.retained().map { event -> event.app }) }
            }.getOrNull()
        }
        error=entries==null
        }
    }
}
@Composable fun AppIcon(id:String) {
    val pm=LocalContext.current.packageManager
    val icon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,id) {
        value=withContext(Dispatchers.IO){ runCatching { pm.getApplicationIcon(id).toBitmap(112,112).asImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(42.dp)) { icon?.let { Image(it,null,Modifier.size(42.dp)) } }
}
