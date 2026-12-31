package com.rizz.rock

import android.Manifest
import android.app.*
import android.app.job.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.*

// Opt-in metadata checks. The installer and APK download remain in the unlocked UI.
class ReleaseJob:JobService() {
    private var running:Job?=null
    override fun onStartJob(params:JobParameters):Boolean {
        running=CoroutineScope(Dispatchers.Main).launch {
            try {
                val prefs=getSharedPreferences("updates",MODE_PRIVATE)
                if(enabled(prefs)) {
                    val start=System.currentTimeMillis()
                    val beta=prefs.getBoolean("preview",true)
                    val (text,r)=withContext(Dispatchers.IO) {
                        val feed=ReleaseSource.list()
                        feed to ReleaseSource.newest(feed,beta)
                    }
                    if(enabled(prefs) && beta==prefs.getBoolean("preview",true) && prefs.getLong("checked",0L)<=start) {
                        prefs.edit().putString("data",text).putLong("checked",start).apply()
                        if(r!=null && r.hash!=prefs.getString("incompatibleHash",null) &&
                            r.tag!=prefs.getString("noticed",null) &&
                            !suppressNotice(r.tag,prefs.getString("skip",null),prefs.getString("reminderTag",null),
                                prefs.getLong("remind",0),start) && show(r.tag))
                            prefs.edit().putString("noticed",r.tag).apply()
                    }
                }
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { /* Offline or invalid feed. Retry on the next scheduled check. */ }
            jobFinished(params,false)
        }
        return true
    }
    override fun onStopJob(params:JobParameters):Boolean {
        running?.cancel()
        return false
    }
    private fun show(tag:String):Boolean {
        val manager=getSystemService(NotificationManager::class.java) ?: return false
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return false
        if(!manager.areNotificationsEnabled()) return false
        manager.createNotificationChannel(NotificationChannel("updates","ROCK updates",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE)
        manager.notify(ID,Notification.Builder(this,"updates").setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("ROCK $tag is available").setContentText("Unlock ROCK to review the update.")
            .setAutoCancel(true).setContentIntent(open).build())
        return true
    }
    companion object {
        private const val ID=144
        private fun enabled(prefs:SharedPreferences)=prefs.getBoolean("daily",true) && prefs.getBoolean("alerts",false)
        fun sync(context:Context):Boolean {
            val scheduler=context.getSystemService(JobScheduler::class.java) ?: return false
            return runCatching {
                if(enabled(context.getSharedPreferences("updates",Context.MODE_PRIVATE))) {
                    scheduler.getPendingJob(ID)!=null || scheduler.schedule(JobInfo.Builder(ID,ComponentName(context,ReleaseJob::class.java))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setRequiresBatteryNotLow(true)
                        .setPeriodic(6*checkInterval).setPersisted(true).build())==JobScheduler.RESULT_SUCCESS
                } else {
                    scheduler.cancel(ID)
                    context.getSystemService(NotificationManager::class.java)?.cancel(ID)
                    true
                }
            }.getOrDefault(false)
        }
    }
}
