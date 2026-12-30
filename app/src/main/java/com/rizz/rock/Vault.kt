package com.rizz.rock

import android.app.Application
import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import androidx.compose.runtime.*
import java.io.File
import java.security.*
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.json.*

val policies = linkedMapOf(0 to "On leaving", 15 to "15 seconds", 30 to "30 seconds", 60 to "1 minute", 300 to "5 minutes", 600 to "10 minutes", -1 to "Until screen off")
data class Event(val time: Long, val action: String, val app: String)
data class Config(
    val apps: Map<String,Int> = emptyMap(), val grace: Int = 0, val theme: Int = 0,
    val history: List<Event> = emptyList(), val days: Int = 0, val ready: Boolean = false,
    val hash: String = "", val salt: String = "", val failures: Int = 0,
    val until: Long = 0, val boot: Int = -1, val strong: Set<String> = emptySet()
) {
    fun json() = JSONObject().put("schema",1).put("apps", JSONObject(apps)).put("grace",grace)
        .put("theme",theme).put("days",days).put("ready",ready).put("hash",hash).put("salt",salt)
        .put("failures",failures).put("until",until).put("boot",boot).put("strong", JSONArray(strong))
        .put("history",JSONArray(history.map { JSONArray(listOf(it.time,it.action,it.app)) }))
    fun retained() = if (days == 0) emptyList() else history.filter { it.time >= System.currentTimeMillis()-days*86400000L }.take(150)
    companion object {
        fun read(o: JSONObject): Config {
            require(o.getInt("schema")==1)
            val a=o.getJSONObject("apps")
            val h=o.getJSONArray("history")
            val s=o.getJSONArray("strong")
            return Config(a.keys().asSequence().associateWith { a.getInt(it) },o.getInt("grace"),o.getInt("theme"),
                List(h.length()) { h.getJSONArray(it).run { Event(getLong(0),getString(1),getString(2)) } },
                o.getInt("days"),o.getBoolean("ready"),o.getString("hash"),o.getString("salt"),o.getInt("failures"),
                o.getLong("until"),o.getInt("boot"),List(s.length()){s.getString(it)}.toSet()).also {
                    require(it.theme in 0..3 && it.days in listOf(0,1,7,30) && it.grace in policies)
                    require(it.apps.values.all { value -> value in policies } && it.failures in 0..100)
                    require(it.hash.isEmpty() == it.salt.isEmpty())
                }
        }
    }
}

private class Vault(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir,"rock.bin"))
    private val key by lazy {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        ks.getKey("rock",null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder("rock",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").setKeySize(256).build())
            generateKey()
        }
    }
    fun load(): Config {
        if (!file.baseFile.exists()) return Config()
        val bytes=file.readFully()
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,bytes,0,12))
        return Config.read(JSONObject(String(cipher.doFinal(bytes,12,bytes.size-12),Charsets.UTF_8)))
    }
    fun save(data: Config) {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key)
        val bytes=cipher.iv + cipher.doFinal(data.json().toString().toByteArray())
        val stream=file.startWrite()
        try { stream.write(bytes); file.finishWrite(stream) }
        catch(e: Exception) { file.failWrite(stream); throw e }
    }
}

fun ByteArray.encode() = Base64.encodeToString(this,Base64.NO_WRAP)
fun String.decode(): ByteArray = Base64.decode(this,Base64.NO_WRAP)

class Rock: Application() {
    val engine=Engine(SystemClock::elapsedRealtime)
    var visibleGate:Challenge?=null
    var data by mutableStateOf(Config())
        private set
    var broken by mutableStateOf(false)
        private set
    var online by mutableStateOf(false)
    var last by mutableLongStateOf(0)
    var revision by mutableLongStateOf(0)
    val boot by lazy { android.provider.Settings.Global.getInt(contentResolver,"boot_count",-1) }
    private val writes=Channel<Pair<Config,CompletableDeferred<Boolean>>>(Channel.UNLIMITED)
    override fun onCreate() {
        super.onCreate()
        val vault=Vault(this)
        try { data=vault.load() } catch(_:Exception) { broken=true; return }
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            for ((value,done) in writes) {
                val ok=runCatching { vault.save(value) }.isSuccess
                if (!ok) withContext(Dispatchers.Main) { broken=true; reset() }
                done.complete(ok)
            }
        }
        if (data.history!=data.retained()) update(data.copy(history=data.retained()))
    }
    fun update(value: Config): Deferred<Boolean> {
        if (broken) return CompletableDeferred(false)
        data=value
        return CompletableDeferred<Boolean>().also { writes.trySend(value to it) }
    }
    fun log(action:String, app:String="") {
        if (data.days==0) return
        update(data.copy(history=(listOf(Event(System.currentTimeMillis(),action,app))+data.retained()).take(150)))
    }
    fun reset() { engine.clear(); revision++ }
    fun policy(value: Config) { reset(); update(value) }
    fun remaining():Long = if (data.boot==boot) (data.until-SystemClock.elapsedRealtime()).coerceAtLeast(0) else Pin.delay(data.failures)
    suspend fun verify(pin:String):Boolean {
        if (data.boot!=boot) update(data.copy(boot=boot,until=SystemClock.elapsedRealtime()+Pin.delay(data.failures))).await()
        val current=data
        if (current.hash.isEmpty() || remaining()>0 || !Pin.valid(pin)) return false
        // Reserve the attempt durably before undertaking expensive work.
        val count=(current.failures+1).coerceAtMost(100)
        if (!update(current.copy(failures=count,until=SystemClock.elapsedRealtime()+Pin.delay(count))).await()) return false
        val matches=withContext(Dispatchers.Default) {
            runCatching { MessageDigest.isEqual(Pin.derive(pin,current.salt.decode()),current.hash.decode()) }.getOrDefault(false)
        }
        return matches && current.hash==data.hash && update(data.copy(failures=0,until=0)).await()
    }
}
