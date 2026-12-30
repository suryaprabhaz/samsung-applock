package com.rizz.rock

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.*
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.security.SecureRandom
import java.text.DateFormat
import java.util.Date

fun stamp(t:Long)=if(t==0L) "None yet" else DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(t))

class MainActivity:SecureActivity() {
    private val catalog by viewModels<Catalog>()
    private var open by mutableStateOf(false)
    private var page by mutableStateOf("rock")
    private var selected by mutableStateOf<Entry?>(null)
    private var refresh by mutableIntStateOf(0)
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val d=rock.data
            val dark=d.theme>=2 || d.theme==0 && isSystemInDarkTheme()
            val scheme=if(dark) darkColorScheme(background=if(d.theme==3) Color.Black else Color(0xff0b101c),
                surface=Color(0xff191f2c),primary=Color(0xffb1cfff),onPrimary=Color(0xff10284a))
                else lightColorScheme(background=Color(0xfff1f3f7),surface=Color.White,primary=ocean)
            MaterialTheme(colorScheme=scheme) {
                Aurora(d.theme==3) {
                    val tab=page in listOf("rock","Apps","Activity history","Settings")
                    val showDock=open && !rock.broken && tab && !WindowInsets.isImeVisible
                    val root=page=="rock" || !open
                    BackHandler(!root) { back() }
                    key(page,open) {
                        LazyColumn(Modifier.align(Alignment.TopCenter).widthIn(max=680.dp).fillMaxSize().safeDrawingPadding().imePadding(),
                            contentPadding=PaddingValues(start=17.dp,end=17.dp,top=15.dp,bottom=if(showDock)134.dp else 32.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            item {
                                if (!root && !tab) TextButton({back()}) { Text("‹   Back") }
                                else Spacer(Modifier.height(if(root)64.dp else 38.dp))
                                Text(if(root) "rock" else page, fontSize=if(root)54.sp else 37.sp,letterSpacing=(-1.5).sp,lineHeight=60.sp,
                                    fontWeight=FontWeight.Bold,modifier=Modifier.padding(8.dp))
                            }
                            if(message.isNotEmpty()) item { Text(message,color=scheme.primary) }
                            when {
                                rock.broken -> item { Panel { Text("Storage unavailable. Protection may be inactive. Restart rock. If the key is lost, clearing app data removes all rules and history.") } }
                                !open -> item { Panel {
                                    Image(painterResource(R.drawable.mark),null,Modifier.background(ink,RoundedCornerShape(24.dp)).size(88.dp))
                                    Text(if(d.ready)"Welcome back" else "Privacy for your apps",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                                    if(d.ready) Text("Verify with your screen lock or biometric to manage protection.")
                                    if(!d.ready) {
                                        Text("Select apps to cover with a secure screen. Android checks your strong biometrics or device lock. A separate rock PIN is optional.")
                                        Text(getString(R.string.disclosure))
                                        Text("No overlay permission needed. Brief previews, split screen and interrupted monitoring can expose content. This is a privacy aid.")
                                    }
                                    Button({authenticate("Open rock"){ ok,_ -> if(ok) {
                                        rock.engine.observe(packageName,false)
                                        open=true
                                        if(!d.ready) { rock.update(rock.data.copy(ready=true));page="Security center" }
                                    }}},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=54.dp)) { Text(if(d.ready)"Unlock rock" else "Verify and continue") }
                                    if(!keys.isDeviceSecure) Line("Set up screen lock"){ settings(Settings.ACTION_SECURITY_SETTINGS) }
                                } }
                                page=="Apps" -> apps(d)
                                page=="rock" -> dashboard(d)
                                else -> item { Details(d) }
                            }
                        }
                    }
                    if(showDock) Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) {
                        Dock(page){selected=null;page=it;message="";picking=false;picked=emptySet()}
                    }
                }
            }
        }
    }
    override fun onPause() {
        if (!busy) open=false
        super.onPause()
    }
    override fun onResume() {
        super.onResume()
        refresh++
        catalog.refresh()
        if(rock.engine.request==null) rock.engine.observe(packageName,false)
    }
    override fun onStop() {
        open=false
        message=""
        query=""
        picked=emptySet()
        picking=false
        page="rock"
        selected=null
        super.onStop()
    }
    private fun back(){ page=when(page){"App settings"->"Apps";"Donate","About","Appearance","Authentication","Security center"->"Settings";else->"rock"};selected=null;message="" }
    private fun settings(action:String) {
        runCatching { startActivity(Intent(action)) }.onFailure { message="Open Android Settings manually" }
    }
    private fun change(title:String,block:()->Unit) {
        authenticate(title){ ok,_ -> if(ok) {open=true;block()} }
    }
    private fun protect(ids:List<String>,enable:Boolean) {
        val commit={
            val d=rock.data
            rock.policy(d.copy(apps=if(enable) ids.associateWith { d.grace }+d.apps else d.apps-ids.toSet(),
                strong=if(enable)d.strong else d.strong-ids.toSet()))
            rock.log(if(enable)"Protection enabled" else "Protection disabled",ids.singleOrNull()?:"${ids.size} apps")
        }
        if(enable) commit() else change("Remove protection",commit)
    }
    private var query by mutableStateOf("")
    private var filter by mutableIntStateOf(0)
    private var recent by mutableStateOf(false)
    private var picking by mutableStateOf(false)
    private var picked by mutableStateOf(setOf<String>())
    private fun LazyListScope.apps(d:Config) {
        val list=catalog.entries
        if(list==null) { item { Text(if(catalog.error)"Could not load apps" else "Loading apps…") };return }
        val visible=list.filter { a ->
            (a.label.contains(query,true) || a.id.contains(query,true)) && when(filter) {
                1 -> a.id in d.apps
                2 -> a.id !in d.apps
                3 -> !a.system
                4 -> a.system
                else -> true
            }
        }.let { if(recent) it.sortedByDescending { a -> a.installed } else it }
        item {
            OutlinedTextField(query,{query=it},label={Text("Search name or package")},singleLine=true,
                shape=RoundedCornerShape(24.dp),modifier=Modifier.fillMaxWidth())
            Choices(listOf("All","Protected","Unprotected","Installed","System"),filter){filter=it}
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("${d.apps.size} protected",Modifier.weight(1f))
                TextButton({recent=!recent}) { Text(if(recent)"Newest" else "A–Z") }
                TextButton({picking=!picking;picked=emptySet()}) { Text(if(picking)"Done" else "Select") }
            }
            if(picking) {
                Line("Select all shown","${picked.size} selected"){ picked=visible.map { it.id }.toSet() }
                Row {
                    Button({protect(picked.toList(),true);picking=false},enabled=picked.isNotEmpty()) { Text("Protect") }
                    TextButton({protect(picked.toList(),false);picking=false},enabled=picked.isNotEmpty()) { Text("Remove") }
                }
            }
            if(visible.isEmpty()) Text("No matching apps")
        }
        items(visible,key={it.id}) { a -> AppRow(a,d) }
    }
    @Composable private fun AppRow(a:Entry,d:Config) {
        fun toggle(){picked=if(a.id in picked)picked-a.id else picked+a.id}
        Surface(shape=RoundedCornerShape(22.dp)) {
            Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                AppIcon(a.id)
                Box(Modifier.weight(1f)) { Line(a.label,a.id){ if(picking)toggle() else {selected=a;page="App settings"} } }
                if(picking) Checkbox(a.id in picked,{toggle()})
                else Switch(a.id in d.apps,{protect(listOf(a.id),it)})
            }
        }
    }
    private fun readiness():String {
        refresh
        return when(biometry()){
            0 -> "Strong biometrics ready"
            11 -> "No strong biometric enrolled"
            12 -> "No compatible biometric sensor"
            1 -> "Sensor unavailable"
            else -> "Strong biometrics unavailable"
        }
    }
    private fun LazyListScope.dashboard(d:Config) {
        item { SummaryCard(rock.online,d.apps.size,readiness(),{page="Apps"},{rock.reset();open=false}) }
        item { Panel {
            Line("Security center",if(rock.online)"Last event • "+stamp(rock.last) else "Turn on accessibility to begin"){page="Security center"}
            Line("Authentication",if(d.hash.isBlank()) "Set up a backup PIN" else "rock PIN enabled"){page="Authentication"}
        } }
        if(d.apps.isNotEmpty()) item { Panel {
            Text("Protected apps",color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
            d.apps.keys.take(4).forEach { id ->
                val a=catalog.entries?.find { it.id==id }
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    AppIcon(id)
                    Box(Modifier.weight(1f)) {
                        Line(a?.label?:id,policies[d.apps[id]].orEmpty()){
                            if(a==null)page="Apps" else {selected=a;page="App settings"}
                        }
                    }
                }
            }
        } }
        item { Panel { Line("Recent activity",d.retained().firstOrNull()?.action?:if(d.days==0)"History is off" else "No events yet"){page="Activity history"} } }
    }
    private val themes=listOf("System","Light","Dark","AMOLED")
    @Composable private fun Details(d:Config) {
        val a=selected
        if(page=="Settings") {
            Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Panel {
                    Line("Authentication","Screen lock, biometrics and PIN"){page="Authentication"}
                    Line("Security center",if(rock.online)"Monitor connected" else "Review monitoring"){page="Security center"}
                    Line("Appearance",themes[d.theme]){page="Appearance"}
                }
                Panel {
                    Line("Donate","Support rock with a one-time UPI tip"){page="Donate"}
                    Line("Send suggestions",feedbackAddress){
                        runCatching {startActivity(Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:$feedbackAddress?subject=rock%20feedback")))}
                            .onFailure { message="Email $feedbackAddress using your preferred app" }
                    }
                    Line("About rock","Version 1.1.0"){page="About"}
                }
            }
            return
        }
        Panel {
            when(page) {
                "Donate" -> Support()
                "App settings" -> if(a!=null) {
                    AppIcon(a.id)
                    Text(a.label,style=MaterialTheme.typography.titleLarge)
                    Text(a.id+" • Installed "+stamp(a.installed))
                    val id=a.id
                    val enabled=id in d.apps
                    Line(if(enabled)"Remove protection" else "Protect app"){protect(listOf(id),!enabled)}
                    Line("Notification privacy","Manage what Android shows for this app"){
                        runCatching {startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,id))}
                            .onFailure {message="Open notification settings in Android"}
                    }
                    if(enabled) {
                        Text("Relock after leaving")
                        Choices(policies.values.toList(),policies.keys.indexOf(d.apps[id])) { i ->
                            change("Change relock time"){rock.policy(rock.data.copy(apps=rock.data.apps+(id to policies.keys.elementAt(i))))}
                        }
                        val strict=id in d.strong
                        Line(if(strict)"Strong biometrics only" else "Standard authentication",
                            if(strict)"Tap to restore device and PIN fallback" else "Tap to require a strong biometric without fallback"){
                            if(!strict && biometry()!=0) message="Enroll a strong biometric first"
                            else change("Change authentication"){rock.policy(rock.data.copy(strong=if(strict) d.strong-id else d.strong+id))}
                        }
                    }
                }
                "Security center" -> {
                    Text(if(rock.online)"Connected" else "Monitoring unavailable",style=MaterialTheme.typography.titleLarge)
                    Line("Accessibility",getString(R.string.disclosure)){settings(Settings.ACTION_ACCESSIBILITY_SETTINGS)}
                    Text("To restart, switch rock off and on there. No overlay permission is required.")
                    Text("Last window • "+stamp(rock.last))
                    Text("Add Lock rock from the Quick Settings tile editor to clear all unlock sessions.")
                    Line("Run diagnostics",readiness()){refresh++;message=if(keys.isDeviceSecure && rock.online)"Screen lock set • Service connected" else "Check screen lock and accessibility"}
                    Line("Battery settings","On Galaxy, check Background usage limits and remove rock from sleeping apps if monitoring stops."){settings(Settings.ACTION_BATTERY_SAVER_SETTINGS)}
                    Line("Remove all protection","Requires device verification"){protect(d.apps.keys.toList(),false)}
                }
                "Authentication" -> {
                    Line(readiness(),"Manage screen lock and enrollment in Android Settings"){settings(Settings.ACTION_SECURITY_SETTINGS)}
                    Text("Standard mode accepts a strong biometric or device credential. If enabled, your rock PIN can also unlock standard apps. Only Android authentication can change security settings.")
                    Text("Default for new apps",fontWeight=FontWeight.Bold)
                    Choices(policies.values.toList(),policies.keys.indexOf(d.grace)){i->
                        change("Change default relock"){rock.policy(rock.data.copy(grace=policies.keys.elementAt(i)))}
                    }
                    Text("Screen off always locks all apps. After three incorrect PINs, delays double from 5 seconds to 640 seconds.")
                    PinSetup(d)
                }
                "Appearance" -> {
                    Text("Color mode")
                    themes.forEachIndexed { i,t -> Line(t,if(d.theme==i)"Selected" else ""){rock.update(rock.data.copy(theme=i))} }
                }
                "Activity history" -> {
                    Text("Keep on device")
                    val options=listOf(0,1,7,30)
                    Choices(listOf("Off","1 day","7 days","30 days"),options.indexOf(d.days)){i->
                        change("Change retention"){
                            val next=rock.data.copy(days=options[i])
                            rock.update(next.copy(history=next.retained()))
                        }
                    }
                    Line("Clear history","Up to 150 events. Turning history off erases records."){change("Clear history"){rock.update(rock.data.copy(history=emptyList()))}}
                    var kind by remember {mutableIntStateOf(0)}
                    val kinds=listOf("All","Monitor","Protection","Unlocked","Authentication","Cancelled")
                    Choices(kinds,kind){kind=it}
                    val events=d.retained().filter {kind==0 || it.action.startsWith(kinds[kind])}
                    if(events.isEmpty()) Text("No events")
                    events.groupBy { DateFormat.getDateInstance().format(Date(it.time)) }.forEach { (day,rows)->
                        Text(day,fontWeight=FontWeight.Bold)
                        rows.forEach { Text(it.action+"  "+it.app+"\n"+DateFormat.getTimeInstance().format(Date(it.time))) }
                    }
                }
                "About" -> {
                    val debug=applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE!=0
                    Text("rock 1.1.0 (2) • "+if(debug)"Debug" else "Optimized")
                    Text("By suryaprabhaz • Independent of Samsung")
                    Text("App locking works offline. Your selected packages, rules and optional history stay encrypted here. Android handles biometrics. Turn off accessibility to stop monitoring. Uninstall to remove data.")
                    Text("Protected content may briefly show or remain visible in Recents, notifications or multi-window mode. Disabling rock disables protection.")
                    listOf("Source" to "","Privacy" to "/blob/main/PRIVACY.md","Licenses" to "/blob/main/NOTICE.md").forEach { (name,path)->
                        Line(name){runCatching{startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/suryaprabhaz/samsung-applock$path")))}.onFailure{message="Browser unavailable"}}
                    }
                }
            }
        }
    }
    @Composable private fun PinSetup(d:Config) {
        var first by remember {mutableStateOf("")}
        var second by remember {mutableStateOf("")}
        Text(if(d.hash.isEmpty())"Set rock PIN" else "Change rock PIN",fontWeight=FontWeight.Bold)
        PinField("6–16 digits",first){first=it}
        PinField("Confirm PIN",second){second=it}
        Button({
            val value=first
            first=""
            second=""
            change("Save rock PIN"){
                lifecycleScope.launch {
                    val salt=SecureRandom().generateSeed(16)
                    val hash=withContext(Dispatchers.Default){Pin.derive(value,salt).encode()}
                    rock.policy(rock.data.copy(hash=hash,salt=salt.encode(),failures=0,until=0,boot=rock.boot))
                    message="PIN configured"
                }
            }
        },enabled=!busy && Pin.valid(first) && first==second){Text("Verify and save")}
        if(d.hash.isNotEmpty()) Line("Remove PIN","Recover with your device credential"){
            change("Remove rock PIN"){rock.policy(rock.data.copy(hash="",salt="",failures=0,until=0))}
        }
    }
}
