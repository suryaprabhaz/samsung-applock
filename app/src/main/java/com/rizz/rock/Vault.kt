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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.*

val policies = linkedMapOf(0 to "On leaving", 15 to "15 seconds", 30 to "30 seconds", 60 to "1 minute", 300 to "5 minutes", 600 to "10 minutes", -1 to "Until screen off")
data class Event(val time: Long, val action: String, val app: String)
data class Rules(val apps:Map<String,Int>, val strong:Set<String>, val grace:Int, val face:Set<String> = emptySet()) {
    fun without(id:String)=copy(apps=apps-id,face=face-id,strong=strong-id)
    fun json()=JSONObject().put("apps",JSONObject(apps)).put("strong",JSONArray(strong)).put("face",JSONArray(face)).put("grace",grace)
    companion object {
        fun read(o:JSONObject):Rules {
            val a=o.getJSONObject("apps")
            val s=o.getJSONArray("strong")
            val apps=a.keys().asSequence().associateWith { a.getInt(it) }
            val grace=o.getInt("grace")
            require(grace in policies && apps.values.all { it in policies })
            val strong=List(s.length()){s.getString(it)}.toSet()
            require(apps.keys.containsAll(strong))
            val face=if(o.has("face")) o.getJSONArray("face").run { List(length()){getString(it)}.toSet() } else emptySet()
            require(apps.keys.containsAll(face) && face.none { it in strong })
            return Rules(apps,strong,grace,face)
        }
    }
}

val profileNames=listOf("Personal","Work","Travel")

data class Config(
    val apps: Map<String,Int> = emptyMap(), val grace: Int = 0, val theme: Int = 3,
    val history: List<Event> = emptyList(), val days: Int = 0, val ready: Boolean = false,
    val hash: String = "", val salt: String = "", val failures: Int = 0,
    val until: Long = 0, val boot: Int = -1, val strong: Set<String> = emptySet(),
    val profile:Int=0, val saved:Map<Int,Rules> = emptyMap(), val places:Map<String,Point> = emptyMap(),
    val face:Set<String> = emptySet()
) {
    val rules get()=Rules(apps,strong,grace,face)
    fun mode(id:String)=when(id) {
        in strong -> AuthMode.STRONG
        in face -> AuthMode.FACE
        else -> AuthMode.STANDARD
    }
    fun withMode(id:String,mode:AuthMode):Config {
        require(id in apps)
        return copy(strong=if(mode==AuthMode.STRONG) strong+id else strong-id,
            face=if(mode==AuthMode.FACE) face+id else face-id)
    }
    fun activate(index:Int):Config {
        require(index in profileNames.indices)
        if (index==profile) return this
        // A new profile inherits every restriction. Only explicit edits can weaken it.
        val target=saved[index] ?: rules
        return copy(profile=index,apps=target.apps,face=target.face,strong=target.strong,grace=target.grace,
            saved=(saved-index)+(profile to rules))
    }
    fun forget(id:String)=copy(apps=apps-id,face=face-id,strong=strong-id,saved=saved.mapValues { it.value.without(id) })
    fun json() = rules.json().put("schema",2).put("profile",profile)
        .put("places",JSONObject().apply { places.forEach { (name,p) -> put(name,JSONArray(listOf(p.lat,p.lon))) } })
        .put("saved",JSONObject().apply { saved.forEach { (i,rules) -> put(i.toString(),rules.json()) } })
        .put("theme",theme).put("days",days).put("ready",ready).put("hash",hash).put("salt",salt)
        .put("failures",failures).put("until",until).put("boot",boot)
        .put("history",JSONArray(history.map { JSONArray(listOf(it.time,it.action,it.app)) }))
    fun retained() = if (days == 0) emptyList() else history.filter { it.time >= System.currentTimeMillis()-days*86400000L }.take(150)
    companion object {
        fun read(o: JSONObject): Config {
            val schema=o.getInt("schema")
            require(schema in 1..2)
            val current=Rules.read(o)
            val profile=if(schema==1) 0 else o.getInt("profile")
            require(profile in profileNames.indices)
            val saved=if(schema==1) JSONObject() else o.getJSONObject("saved")
            val other=saved.keys().asSequence().associate { key ->
                val index=key.toInt()
                require(index in profileNames.indices && index!=profile)
                index to Rules.read(saved.getJSONObject(key))
            }
            val h=o.getJSONArray("history")
            return Config(current.apps,current.grace,o.getInt("theme"),
                List(h.length()) { h.getJSONArray(it).run { Event(getLong(0),getString(1),getString(2)) } },
                o.getInt("days"),o.getBoolean("ready"),o.getString("hash"),o.getString("salt"),o.getInt("failures"),
                o.getLong("until"),o.getInt("boot"),current.strong,profile,other,
                listOf("Home","Hostel").mapNotNull { name ->
                    o.optJSONObject("places")?.optJSONArray(name)?.let { name to Point(it.getDouble(0),it.getDouble(1)) }
                }.toMap(),current.face).also {
                    require(it.theme in 0..3 && it.days in listOf(0,1,7,30) && it.grace in policies)
                    require(it.apps.values.all { value -> value in policies } && it.failures in 0..100)
                    require(it.hash.isEmpty() == it.salt.isEmpty())
                    require(it.until>=0 && it.history.size<=150)
                    if(it.hash.isNotEmpty()) require(it.hash.decode().size==32 && it.salt.decode().size==16)
                    require(it.places.values.all { p -> p.lat in -90.0..90.0 && p.lon in -180.0..180.0 })
                }
        }
    }
}

internal class Vault(context: Context, name:String="rock.bin") {
    private val file = AtomicFile(File(context.noBackupFilesDir,name))
    private val key by lazy {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        ks.getKey("rock",null) as? SecretKey ?: run {
            check(!file.baseFile.exists()) { "Missing key for existing vault" }
            KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder("rock",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").setKeySize(256).build())
            generateKey()
            }
        }
    }
    fun load(): Config {
        if (!file.baseFile.exists() && !File(file.baseFile.path+".bak").exists()) return Config()
        val bytes=file.openRead().use { input ->
            require(input.channel.size() in 28L..4_194_304L)
            input.readBytes()
        }
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,bytes,0,12))
        return Config.read(JSONObject(String(cipher.doFinal(bytes,12,bytes.size-12),Charsets.UTF_8)))
    }
    fun save(data: Config) {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key)
        val bytes=cipher.iv + cipher.doFinal(data.json().toString().toByteArray())
        require(bytes.size<=4_194_304)
        val stream=file.startWrite()
        try { stream.write(bytes); file.finishWrite(stream) }
        catch(e: Exception) { file.failWrite(stream); throw e }
        // AtomicFile can log a rename error without throwing.
        check(file.readFully().contentEquals(bytes))
    }
}

fun ByteArray.encode() = Base64.encodeToString(this,Base64.NO_WRAP)
fun String.decode(): ByteArray = Base64.decode(this,Base64.NO_WRAP)

class Rock: Application() {
    val places by lazy { Places(this) }
    val engine=Engine({ places.trusted() },SystemClock::elapsedRealtime)
    val labels=android.util.LruCache<String,String>(256)
    fun loadLabel(id:String):String {
        labels.get(id)?.let { return it }
        return runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(id,0)).toString()
            .also { labels.put(id,it) } }.getOrDefault(id)
    }
    var visibleGate:Challenge?=null
    var topGate:Challenge?=null
    var onCoverShown:((Challenge)->Unit)?=null
    var onCoverStopped:((Challenge)->Unit)?=null
    var data by mutableStateOf(Config())
        private set
    var loading by mutableStateOf(true)
        private set
    private val appScope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    @Volatile private var readySignal=CompletableDeferred<Unit>()
    suspend fun awaitRules() { readySignal.await() }
    var enterManagement:(()->Unit)?=null
    var onRulesLoaded:(()->Unit)?=null
    var broken by mutableStateOf(false)
        private set
    var readOnly by mutableStateOf(false)
        private set
    private val pinLock=Mutex()
    var stopMonitoring:(()->Unit)?=null
    var launchFailures=0
    var online by mutableStateOf(false)
    var last by mutableLongStateOf(0)
    var managementEpoch by mutableLongStateOf(0)
        private set
    val boot by lazy { android.provider.Settings.Global.getInt(contentResolver,"boot_count",-1) }
    private val writes=Channel<Pair<Config,CompletableDeferred<Boolean>>>(Channel.UNLIMITED)
    override fun onCreate() {
        super.onCreate()
        val vault=Vault(this)
        startVault(vault)
    }
    fun retryVault() {
        if(broken && !loading) {
            readySignal=CompletableDeferred()
            startVault(Vault(this))
        }
    }
    private fun startVault(vault:Vault) {
        loading=true
        appScope.launch {
            val loaded=withContext(Dispatchers.IO) { runCatching { vault.load() }.getOrNull() }
            broken=loaded==null
            if(loaded!=null) {
                data=loaded
                loading=false
                startWriter(vault)
            }
            if(broken) loading=false else onRulesLoaded?.invoke()
            readySignal.complete(Unit)
        }
    }
    private fun startWriter(vault:Vault) {
        val dataAtLoad=data
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            var committed=dataAtLoad
            for ((value,done) in writes) {
                val ok=runCatching { vault.save(value) }.isSuccess
                if(ok) {
                    committed=value
                    done.complete(true)
                } else {
                    withContext(Dispatchers.Main) {
                        readOnly=true
                        data=committed
                        lockDeviceSessions()
                        places.refresh()
                        writes.close()
                    }
                    done.complete(false)
                    for((_,pending) in writes) pending.complete(false)
                    break
                }
            }
        }
        val protectedApps=data.apps.keys
        CoroutineScope(Dispatchers.IO).launch { protectedApps.forEach { loadLabel(it) } }
        if (data.history!=data.retained()) update(data.copy(history=data.retained()))
    }
    fun update(value: Config): Deferred<Boolean> {
        if (loading || broken || readOnly) return CompletableDeferred(false)
        data=value
        return CompletableDeferred<Boolean>().also { if(writes.trySend(value to it).isFailure) it.complete(false) }
    }
    fun log(action:String, app:String="") {
        if (data.days==0) return
        update(data.copy(history=(listOf(Event(System.currentTimeMillis(),action,app))+data.retained()).take(150)))
    }
    fun reset() { engine.clear() }
    fun lockDeviceSessions() { managementEpoch++; reset() }
    fun policy(value: Config): Deferred<Boolean> { reset(); return update(value) }
    fun remaining():Long = if (data.boot==boot) (data.until-SystemClock.elapsedRealtime()).coerceAtLeast(0) else Pin.delay(data.failures)
    suspend fun verify(pin:String):Boolean = pinLock.withLock {
        if(readOnly || broken || !Pin.valid(pin)) return false
        val epoch=managementEpoch
        if (data.boot!=boot && !update(data.copy(boot=boot,until=SystemClock.elapsedRealtime()+Pin.delay(data.failures))).await()) return false
        val current=data
        if (current.hash.isEmpty() || remaining()>0 || epoch!=managementEpoch) return false
        // Reserve the attempt durably before undertaking expensive work.
        val count=(current.failures+1).coerceAtMost(100)
        if (!update(current.copy(failures=count,until=SystemClock.elapsedRealtime()+Pin.delay(count))).await()) return false
        val matches=withContext(Dispatchers.Default) {
            runCatching { MessageDigest.isEqual(Pin.derive(pin,current.salt.decode()),current.hash.decode()) }.getOrDefault(false)
        }
        matches && epoch==managementEpoch && current.hash==data.hash && current.salt==data.salt &&
            update(data.copy(failures=0,until=0)).await() && epoch==managementEpoch && !readOnly
    }
}
