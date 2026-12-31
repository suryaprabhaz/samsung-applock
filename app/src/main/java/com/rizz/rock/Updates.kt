package com.rizz.rock

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import androidx.core.content.edit
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import org.json.JSONArray
import java.io.*
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

class UpdateFiles: FileProvider()

private const val repo="suryaprabhaz/samsung-applock"
private const val day=86_400_000L
internal const val checkInterval=60*60*1000L
internal fun cacheUsable(manual:Boolean,now:Long,checked:Long)=
    !manual && checked>0 && now-checked in 0 until checkInterval
internal fun suppressNotice(tag:String,skip:String?,reminderTag:String?,until:Long,now:Long)=
    tag==skip || (tag==reminderTag && until-now in 1..day)
internal class SignerMismatch:SecurityException()
private const val maxApk=100_000_000L
data class Release(val tag:String,val name:String,val hash:String,val size:Long,val notes:String) {
    val link get()="https://github.com/$repo/releases/download/$tag/$name"
}
fun versionNumber(version:String):Long? {
    val match=Regex("""v?([0-9]{1,6})\.([0-9]{1,6})\.([0-9]{1,6})""").matchEntire(version) ?: return null
    return match.groupValues.drop(1).fold(0L) { total,part -> total*1_000_000L+part.toLong() }
}

object ReleaseSource {
    fun newest(json:String,previews:Boolean,installed:String=BuildConfig.VERSION_NAME):Release? {
        val rows=JSONArray(json)
        var best:Release?=null
        var high=requireNotNull(versionNumber(installed))
        for(i in 0 until rows.length()) {
            val row=rows.optJSONObject(i) ?: continue
            val tag=row.optString("tag_name")
            val version=versionNumber(tag) ?: continue
            if(!tag.startsWith("v") || version<=high || row.optBoolean("draft") ||
                (!previews && row.optBoolean("prerelease"))) continue
            val assets=row.optJSONArray("assets") ?: continue
            for(j in 0 until assets.length()) {
                val a=assets.optJSONObject(j) ?: continue
                val name=a.optString("name")
                if(name.lowercase() !in listOf("rock-$tag-release.apk","rock-$tag-debug.apk")) continue
                val hash=a.optString("digest").takeIf { it.startsWith("sha256:") }?.substringAfter(":") ?: continue
                val size=a.optLong("size")
                if(!hash.matches(Regex("[0-9a-f]{64}")) || size !in 1..maxApk) continue
                best=Release(tag,name,hash,size,row.optString("body").trim().take(1800))
                high=version
                if(name.endsWith("-release.apk")) break
            }
        }
        return best
    }

    internal fun allowed(url:URL)=url.protocol=="https" && url.userInfo==null &&
        (url.port==-1 || url.port==443) && url.host in setOf("api.github.com","github.com",
            "release-assets.githubusercontent.com","objects.githubusercontent.com")

    // Only use our repository and GitHub's HTTPS asset redirects. Never send app or device data.
    private fun <T> read(address:String,consume:(InputStream)->T):T {
        var url=URL(address)
        repeat(5) {
            require(allowed(url))
            val connection=url.openConnection() as HttpsURLConnection
            connection.connectTimeout=10000
            connection.readTimeout=18000
            connection.useCaches=false
            connection.setRequestProperty("Cache-Control","no-cache")
            connection.instanceFollowRedirects=false
            connection.setRequestProperty("User-Agent","rock-android")
            try {
                when(connection.responseCode) {
                    200 -> return connection.inputStream.buffered().use(consume)
                    301,302,303,307,308 -> url=URL(url,connection.getHeaderField("Location") ?: error("No redirect"))
                    else -> throw IOException("GitHub unavailable")
                }
            } finally { connection.disconnect() }
        }
        throw IOException("Too many redirects")
    }
    fun list():String=read("https://api.github.com/repos/$repo/releases?per_page=30") { stream ->
        val out=ByteArrayOutputStream()
        val buf=ByteArray(8192)
        while(true) {
            val n=stream.read(buf)
            if(n<0) break
            require(out.size()+n<=2_000_000)
            out.write(buf,0,n)
        }
        out.toString("UTF-8")
    }
    fun fetch(r:Release,file:File,progress:(Float)->Unit) {
        read(r.link) { stream ->
            file.outputStream().use { out ->
                var length=0L
                val bytes=ByteArray(65536)
                var last=0f
                while(true) {
                    val n=stream.read(bytes)
                    if(n<0) break
                    length+=n
                    require(length<=r.size)
                    out.write(bytes,0,n)
                    val value=length.toFloat()/r.size
                    if(value-last>.012f){progress(value);last=value}
                }
                require(length==r.size)
            }
        }
    }
    internal fun verifyBytes(file:File,r:Release) {
        require(file.length()==r.size)
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer=ByteArray(65536)
            while(true) {
                val n=input.read(buffer)
                if(n<0) break
                digest.update(buffer,0,n)
            }
        }
        require(digest.digest().joinToString("") { "%02x".format(it) }==r.hash)
    }
    fun verify(context:Context,file:File,r:Release) {
        verifyBytes(file,r)
        val pm=context.packageManager
        val flag=PackageManager.GET_SIGNING_CERTIFICATES
        val installed=pm.getPackageInfo(context.packageName,flag)
        val next=requireNotNull(pm.getPackageArchiveInfo(file.path,flag))
        require(next.packageName==installed.packageName && "v"+next.versionName==r.tag)
        require(next.longVersionCode>installed.longVersionCode)
        val signers=requireNotNull(installed.signingInfo).apkContentsSigners.toSet()
        if(signers.isEmpty() || requireNotNull(next.signingInfo).apkContentsSigners.toSet()!=signers)
            throw SignerMismatch()
    }
}

class Updates(private val app:Application):AndroidViewModel(app) {
    private val prefs=app.getSharedPreferences("updates",Context.MODE_PRIVATE)
    private val folder=File(app.cacheDir,"updates")
    private val apk=File(folder,"rock.apk")
    var automatic by mutableStateOf(prefs.getBoolean("daily",true))
        private set
    var alerts by mutableStateOf(prefs.getBoolean("alerts",false))
        private set
    var previews by mutableStateOf(prefs.getBoolean("preview",true))
        private set
    var downloadAuto by mutableStateOf(prefs.getBoolean("download",false))
        private set
    var checking by mutableStateOf(false)
        private set
    var progress by mutableStateOf<Float?>(null)
        private set
    var release by mutableStateOf<Release?>(null)
        private set
    var ready by mutableStateOf(false)
        private set
    var banner by mutableStateOf(false)
        private set
    var status by mutableStateOf("Installed • "+BuildConfig.VERSION_NAME)
        private set
    val working get()=checking || progress!=null

    fun notifications(on:Boolean) {
        alerts=on && automatic
        prefs.edit { putBoolean("alerts",alerts) }
        if(!ReleaseJob.sync(app) && alerts) {
            alerts=false
            prefs.edit { putBoolean("alerts",false) }
            status="Could not schedule checks. Try again later."
        }
    }
    fun options(auto:Boolean=automatic,beta:Boolean=previews,download:Boolean=downloadAuto) {
        if(working) return
        val changed=beta!=previews
        val enabled=auto && !automatic
        automatic=auto
        previews=beta
        downloadAuto=download && automatic
        prefs.edit {putBoolean("daily",automatic).putBoolean("preview",previews).putBoolean("download",downloadAuto) }
        if(!automatic) { banner=false;notifications(false) }
        if(changed || enabled) {release=null;ready=false;banner=false;check(true)}
        else if(downloadAuto && release!=null && !ready && !hidden(requireNotNull(release),System.currentTimeMillis())) download()
    }
    var incompatible by mutableStateOf(false)
        private set
    private fun incompatible(r:Release) {
        ready=false
        incompatible=true
        status="This APK was signed with a different key. Android cannot update this installation. Keep your installed copy to preserve your rules."
        prefs.edit { putString("incompatibleHash",r.hash) }
    }
    fun dismiss(skip:Boolean) {
        banner=false
        prefs.edit {
            if(skip) putString("skip",release?.tag)
            else {
                putString("reminderTag",release?.tag)
                putLong("remind",System.currentTimeMillis()+day)
            }
        }
    }
    private fun hidden(r:Release,now:Long)=suppressNotice(r.tag,prefs.getString("skip",null),
        prefs.getString("reminderTag",null),prefs.getLong("remind",0L),now)

    private var loadedAt=0L
    fun check(manual:Boolean=false) {
        if(working || (!manual && !automatic)) return
        val now=System.currentTimeMillis()
        val cached=prefs.getString("data",null)
        val checked=prefs.getLong("checked",0L)
        val fresh=cached!=null && cacheUsable(manual,now,prefs.getLong("checked",0L))
        if(fresh && release!=null && ready && apk.exists() && prefs.getLong("checked",0L)==loadedAt) {
            banner=!hidden(requireNotNull(release),now)
            return
        }
        checking=true
        status="Checking GitHub…"
        viewModelScope.launch {
            try {
                val candidate=withContext(Dispatchers.IO) {
                    val text=if(fresh) requireNotNull(cached) else ReleaseSource.list()
                    val found=ReleaseSource.newest(text,previews)
                    if(!fresh) prefs.edit {putString("data",text).putLong("checked",now) }
                    found
                }
                ready=false
                loadedAt=if(fresh) checked else now
                release=candidate
                incompatible=false
                val hidden=candidate!=null && !manual && hidden(candidate,now)
                banner=candidate!=null && !manual && !hidden
                status=when {
                    candidate!=null -> "${candidate.tag} available"
                    !previews -> "No newer stable release. Enable Include previews to see preview builds."
                    else -> "You’re up to date"
                }
                if(candidate!=null && prefs.getString("incompatibleHash",null)==candidate.hash) {
                    incompatible(candidate)
                } else if(candidate!=null && apk.exists()) {
                    try {
                        withContext(Dispatchers.IO) { ReleaseSource.verify(app,apk,candidate) }
                        ready=true
                        status="Verified • Ready to install"
                    } catch(e:CancellationException) { throw e }
                    catch(_:SignerMismatch) { apk.delete();incompatible(candidate) }
                    catch(_:Exception) { apk.delete() }
                } else if(candidate==null) apk.delete()
                checking=false
                if(candidate!=null && !ready && !incompatible && !hidden && downloadAuto) download()
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { status="Couldn’t check GitHub. Try again later." }
            finally { checking=false }
        }
    }
    // Recover an interrupted installer handoff even when automatic checks
    // are disabled or the phone has gone offline. Recheck again at install.
    fun recover() {
        if(working || ready || incompatible || !apk.exists()) return
        val cached=prefs.getString("data",null) ?: return
        checking=true
        viewModelScope.launch {
            try {
                val r=withContext(Dispatchers.IO) {
                    val candidate=ReleaseSource.newest(cached,previews) ?: return@withContext null
                    ReleaseSource.verify(app,apk,candidate)
                    candidate
                }
                if(r!=null) {
                    release=r
                    ready=true
                    status="Verified • Ready to install"
                }
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { apk.delete();status="Cached update unavailable. Check again." }
            finally { checking=false }
        }
    }

    fun download() {
        val r=release ?: return
        if(working || incompatible) return
        progress=0f
        status="Downloading ${r.tag}"
        viewModelScope.launch {
            val part=File(folder,"pending.apk")
            try {
                withContext(Dispatchers.IO) {
                    folder.mkdirs()
                    for(attempt in 0..1) {
                        try {
                            ReleaseSource.fetch(r,part) { fraction ->
                                ensureActive()
                                launch(Dispatchers.Main){progress=fraction}
                            }
                            break
                        } catch(e:IOException) {
                            if(attempt!=0) throw e
                            delay(1200)
                        }
                    }
                    ensureActive()
                    ReleaseSource.verify(app,part,r)
                    ensureActive()
                    check(part.renameTo(apk))
                }
                ready=true
                status="Verified • Ready to install"
            } catch(e:CancellationException){throw e}
            catch(_:SignerMismatch) { incompatible(r) }
            catch(_:Exception){
                ready=false
                status="Download or signature check failed. Your installed version is unchanged."
            } finally {part.delete();progress=null}
        }
    }
    fun install(activity:MainActivity) {
        if(!ready || working) return
        val candidate=release ?: return
        if(!app.packageManager.canRequestPackageInstalls()) {
            status="Android requires permission to open the installer. Return here and tap Install when ready."
            runCatching { activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,("package:"+app.packageName).toUri())) }
                .onFailure {status="Installation is restricted by this device."}
            return
        }
        checking=true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ReleaseSource.verify(app,apk,candidate) }
                if(!activity.canInstall() || !activity.hasWindowFocus()) {
                    status="Return to ROCK and tap Install update again."
                    return@launch
                }
                val uri=FileProvider.getUriForFile(app,app.packageName+".updates",apk)
                activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            } catch(e:CancellationException){throw e}
            catch(_:SignerMismatch) { incompatible(candidate) }
            catch(_:android.content.ActivityNotFoundException) {status="No Android installer is available. Check device restrictions."}
            catch(_:Exception) {status="Couldn’t open a verified update. Check again.";ready=false}
            finally {checking=false}
        }
    }
}
