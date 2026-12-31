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

import kotlinx.coroutines.channels.Channel
import androidx.compose.foundation.lazy.LazyListState

// Launcher visibility can disappear temporarily. Only a confirmed uninstall deletes policy.
class RemovedPackage: BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(intent.action!=Intent.ACTION_PACKAGE_FULLY_REMOVED || intent.getBooleanExtra(Intent.EXTRA_REPLACING,false)) return
        val id=intent.data?.schemeSpecificPart ?: return
        val app=context.rock
        val pending=goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                app.awaitRules()
                app.labels.remove(id)
                app.engine.forget(id)
                val next=app.data.forget(id)
                if(next!=app.data) app.update(next).await()
            } finally { pending.finish() }
        }
    }
}

data class Entry(val id:String,val label:String,val system:Boolean,val installed:Long,val updated:Long=0)
class Catalog(private val app:Application):AndroidViewModel(app) {
    var entries by mutableStateOf<List<Entry>?>(null)
        private set
    var error by mutableStateOf(false)
        private set
    private val requests=Channel<Unit>(Channel.CONFLATED)
    private var generation=0L
    fun refresh() { generation++; requests.trySend(Unit) }
    init {
        viewModelScope.launch {
            for(signal in requests) {
                app.rock.awaitRules()
                val scanId=generation
                val config=app.rock.data
                val result=withContext(Dispatchers.IO) { runCatching { scan(config) } }
                if(scanId!=generation) continue
                error=result.isFailure
                result.onSuccess { fresh ->
                    val ids=fresh.mapTo(mutableSetOf()) { it.id }
                    picked=picked.intersect(ids)
                    if(selected !in ids) {
                        selected=null
                        if(page=="App settings") page="Apps"
                    }
                    entries=fresh
                    fresh.filter { it.id in app.rock.data.apps }.forEach { app.rock.labels.put(it.id,it.label) }
                }
            }
        }
    }
    private fun scan(config:Config):List<Entry> {
        val pm=app.packageManager
        val excluded=listOf(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            Intent(Intent.ACTION_DIAL,"tel:".toUri()),Intent(android.provider.Settings.ACTION_SETTINGS))
            .flatMap { intent -> pm.queryIntentActivities(intent,0).map { it.activityInfo.packageName } }.toSet()
        val source=pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
            .map { it.activityInfo.applicationInfo }.distinctBy { it.packageName }
            .filter { a -> val p=a.packageName
                a.enabled && p !in excluded && p!=app.packageName && p!="android" &&
                (a.flags and ApplicationInfo.FLAG_SYSTEM==0 ||
                    listOf("systemui","permissioncontroller","emergency","incallui","biometric","packageinstaller","dialer","safetyhub","setupwizard","keyguard").none { p.contains(it) })
            }.mapNotNull { a ->
                try {
                    val info=pm.getPackageInfo(a.packageName,0)
                    Entry(a.packageName,a.loadLabel(pm).toString(),a.flags and ApplicationInfo.FLAG_SYSTEM!=0,
                        info.firstInstallTime,info.lastUpdateTime)
                } catch(_:android.content.pm.PackageManager.NameNotFoundException) { null }
                catch(_:RuntimeException) { Entry(a.packageName,a.packageName,a.flags and ApplicationInfo.FLAG_SYSTEM!=0,0) }
            }
        return prioritize(source,config.apps.keys,config.retained().map { it.app })
    }

    // Only non-secret UI state survives a temporary departure or rotation.
    var page by mutableStateOf("Apps")
    var selected by mutableStateOf<String?>(null)
    var query by mutableStateOf("")
    var filter by mutableIntStateOf(0)
    var source by mutableIntStateOf(0)
    var alphabetic by mutableStateOf(false)
    var picking by mutableStateOf(false)
    var picked by mutableStateOf(setOf<String>())
    var historyFilter by mutableIntStateOf(0)
    val scroll=mutableMapOf<String,LazyListState>()
    val donation=Donation()
}

@Composable fun AppIcon(id:String,updated:Long=0) {
    val pm=LocalContext.current.packageManager
    val icon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null,id,updated) {
        value=withContext(Dispatchers.IO){ runCatching { pm.getApplicationIcon(id).toBitmap(112,112).asImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(42.dp)) { icon?.let { Image(it,null,Modifier.size(42.dp)) } }
}
