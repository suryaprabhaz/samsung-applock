package com.rizz.rock

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import kotlinx.coroutines.*

internal fun Context.canCheckSwitches():Boolean = runCatching {
    getSystemService(AppOpsManager::class.java)?.unsafeCheckOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,Process.myUid(),packageName)==AppOpsManager.MODE_ALLOWED
}.getOrDefault(false)

// One candidate in memory, discarded after the check. A pause with no more
// recent resume is ambiguous, never evidence that an app is still visible.
internal class RecentTask(private val now:Long) {
    private var at=now-4000L
    var candidate:String?=null
        private set
    fun event(time:Long,id:String,resumed:Boolean) {
        if(time !in at..now) return
        if(resumed || id==candidate) {
            candidate=if(resumed) id else null
            at=time
        }
    }
}

internal class SwitchRecovery(private val context:Context,private val recover:(String)->Unit) {
    private var job:Job?=null
    fun cancel() { job?.cancel();job=null }
    fun check() {
        cancel()
        val epoch=context.rock.managementEpoch
        job=CoroutineScope(Dispatchers.Main).launch {
            // Coalesce a switch burst. Allow a second read for delayed Android delivery.
            for(wait in listOf(300L,850L)) {
                delay(wait)
                if(epoch!=context.rock.managementEpoch || !context.awake) return@launch
                val candidate=withContext(Dispatchers.IO) {
                    if(!context.canCheckSwitches()) return@withContext null
                    runCatching {
                        val now=System.currentTimeMillis()
                        val events=context.getSystemService(UsageStatsManager::class.java)
                            ?.queryEvents(now-4000L,now+1) ?: return@runCatching null
                        val item=UsageEvents.Event()
                        val recent=RecentTask(now)
                        while(events.getNextEvent(item)) {
                            when(item.eventType) {
                                UsageEvents.Event.ACTIVITY_RESUMED -> recent.event(item.timeStamp,item.packageName,true)
                                UsageEvents.Event.ACTIVITY_PAUSED -> recent.event(item.timeStamp,item.packageName,false)
                            }
                        }
                        recent.candidate
                    }.getOrNull()
                }
                if(!context.canCheckSwitches() || epoch!=context.rock.managementEpoch || !context.awake) return@launch
                if(candidate!=null && candidate in context.rock.data.apps) {
                    recover(candidate)
                    return@launch
                }
            }
        }
    }
}
