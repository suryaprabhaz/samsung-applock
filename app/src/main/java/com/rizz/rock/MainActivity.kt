package com.rizz.rock

import android.content.Intent
import androidx.core.net.toUri
import androidx.core.content.edit
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.*
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    private val updates by viewModels<Updates>()
    private val welcome by lazy {getSharedPreferences("welcome",MODE_PRIVATE)}
    private var open by mutableStateOf(false)
    private var intro by mutableStateOf(false)
    private var page by mutableStateOf("Apps")
    private var selected by mutableStateOf<Entry?>(null)
    private var refresh by mutableIntStateOf(0)
    private var attempted=false
    private var revealed=false
    private var resumeUpdates=false
    private val tabs=listOf("Apps","Security","Settings")

    private fun login() {
        if(busy || open || rock.broken || !keys.isDeviceSecure || !awake) return
        attempted=true
        authenticate("Unlock rock"){ok,_ ->
            if(ok && !isFinishing && !isDestroyed) {
                rock.engine.observe(packageName,false)
                intro=welcome.getInt("version",0)<BuildConfig.VERSION_CODE
                open=true
                revealed=true
                if(!intro) {
                    if(resumeUpdates) page="Updates"
                    resumeUpdates=false
                    updates.check()
                }
            }
        }
    }
    private fun enter(support:Boolean=false) {
        welcome.edit {putInt("version",BuildConfig.VERSION_CODE)}
        val newUser=!rock.data.ready
        if(newUser) rock.update(rock.data.copy(ready=true))
        page=when {support->"Donate";newUser->"Security center";else->"Apps"}
        intro=false
        updates.check()
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val d=rock.data
            RockTheme(d.theme) {
                val dark=tone.background.luminance()<.3f
                SideEffect {
                    androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {
                        isAppearanceLightStatusBars=open && !intro && !dark
                        isAppearanceLightNavigationBars=open && !intro && !dark
                    }
                }
                when {
                    rock.broken -> Box(Modifier.fillMaxSize().background(tone.background).safeDrawingPadding().padding(30.dp),
                        contentAlignment=Alignment.Center) {Text("Storage unavailable. Protection may be inactive. Restart rock. Clearing app data removes all rules and history.")}
                    !open -> LoginScreen(d.ready,busy,keys.isDeviceSecure,message,::login){settings(Settings.ACTION_SECURITY_SETTINGS)}
                    intro -> {
                        BackHandler {enter()}
                        Intro(!d.ready,{enter()},{enter(true)})
                    }
                    else -> Content(d)
                }
            }
        }
    }
    @OptIn(ExperimentalLayoutApi::class)
    @Composable private fun Content(d:Config) {
        val dock=page in tabs && !WindowInsets.isImeVisible
        BackHandler(page!="Apps" || picking || query.isNotEmpty()) {
            if(page=="Apps" && picking){picking=false;picked=emptySet()}
            else if(page=="Apps" && query.isNotEmpty())query=""
            else back()
        }
        Box(Modifier.fillMaxSize().background(tone.background).safeDrawingPadding().imePadding()) {
            AnimatedContent(page,modifier=Modifier.align(Alignment.TopCenter).widthIn(max=670.dp).fillMaxSize(),
                transitionSpec={
                    val dir=if(targetState in tabs && initialState !in tabs)-1 else 1
                    (fadeIn(tween(200))+slideInHorizontally(tween(310)){it*dir/8}) togetherWith
                        (fadeOut(tween(125))+slideOutHorizontally(tween(190)){-it*dir/10})
                },label="pages") { screen ->
                LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(start=17.dp,end=17.dp,top=20.dp,
                    bottom=if(dock)120.dp else 36.dp)) {
                    item { Header(screen,d) }
                    if(message.isNotBlank())item {Text(message,color=tone.primary,modifier=Modifier.padding(vertical=12.dp))}
                    if(screen=="Apps") apps(d)
                    else item {Details(d,screen)}
                }
            }
            if(dock) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(110.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent,tone.background.copy(.92f)))))
                Box(Modifier.align(Alignment.BottomCenter)) {
                    Dock(page){page=it;selected=null;message="";picking=false;picked=emptySet()}
                }
            }
        }
    }
    private val searchFocus=FocusRequester()
    @Composable private fun Header(screen:String,d:Config) {
        Row(Modifier.fillMaxWidth().padding(bottom=18.dp),verticalAlignment=Alignment.CenterVertically) {
            if(screen in tabs) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("rock",style=MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.size(24.dp).background(tone.primary.copy(.14f),CircleShape),contentAlignment=Alignment.Center){
                            Symbol(R.drawable.ic_notification,null,21,tone.primary)
                        }
                    }
                    val n=d.apps.size
                    Text(when(screen){"Apps"->"$n "+if(n==1)"app locked" else "apps locked"
                        "Security"->"Security settings";else->"Preferences"},style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant)
                }
                when(screen) {
                    "Apps" -> {
                        Orb(R.drawable.ic_search,"Find an app") {searchFocus.requestFocus()}
                        Orb(R.drawable.ic_gear,"Settings"){page="Settings"}
                    }
                    "Security" -> Orb(R.drawable.ic_notification,"Lock all sessions"){lockAll()}
                    else -> Orb(R.drawable.ic_heart,"Support rock"){page="Donate"}
                }
            } else {
                Orb(R.drawable.ic_back,"Back"){back()}
                Spacer(Modifier.width(12.dp))
                Text(screen,style=MaterialTheme.typography.headlineSmall)
            }
        }
    }
    private fun lockAll() {
        rock.reset()
        open=false
        attempted=true
        message="All sessions locked"
    }
    override fun onPostResume() {
        super.onPostResume()
        if(!attempted && !open && !busy) window.decorView.post {
            if(!attempted && !isFinishing && !isDestroyed && lifecycle.currentState==androidx.lifecycle.Lifecycle.State.RESUMED) login()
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
        if(!busy || revealed) attempted=false
        revealed=false
        message=""
        query=""
        picked=emptySet()
        picking=false
        resumeUpdates=page=="Updates" && updates.ready
        page="Apps"
        selected=null
        super.onStop()
    }
    private fun back(){
        page=when(page) {
            "App settings"->"Apps"
            "Updates","Donate","About rock","Appearance"->"Settings"
            "Authentication","Security center","Activity history"->"Security"
            else->"Apps"
        }
        selected=null
        message=""
    }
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
    private var picking by mutableStateOf(false)
    private var picked by mutableStateOf(setOf<String>())
    @Composable private fun SearchField() {
        val focus=LocalFocusManager.current
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).background(tone.surface,CircleShape).padding(horizontal=15.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
            Symbol(R.drawable.ic_search,size=18,tint=tone.onSurfaceVariant)
            BasicTextField(query,{query=it},modifier=Modifier.weight(1f).focusRequester(searchFocus)
                .semantics {contentDescription="Search apps"}.padding(vertical=11.dp),singleLine=true,
                textStyle=MaterialTheme.typography.bodyLarge.copy(color=tone.onSurface),
                cursorBrush=SolidColor(tone.primary),decorationBox={inner->
                    if(query.isEmpty())Text("Search apps…",color=tone.onSurfaceVariant)
                    inner()
                })
            if(query.isNotBlank())IconButton({query="";focus.clearFocus()}) {Symbol(R.drawable.ic_close,"Clear search",18)}
        }
    }
    private fun LazyListScope.apps(d:Config) {
        item(key="search") { SearchField() }
        item(key="filters"){Box(Modifier.padding(vertical=9.dp)) {
            Segments(listOf("All","Locked","Unlocked"),filter){filter=it}
        }}
        if(!rock.online) item(key="warning"){
            Panel { Line("Monitoring is off","Review accessibility access"){page="Security center"} }
            Spacer(Modifier.height(12.dp))
        }
        if(updates.banner) item(key="update"){
            Panel {
                Line("Update available",updates.status){page="Updates"}
                TextButton({updates.dismiss(false)}){Text("Remind me tomorrow")}
            }
            Spacer(Modifier.height(12.dp))
        }
        val list=catalog.entries
        if(list==null) {
            item {if(catalog.error)Line("Couldn’t load apps","Tap to retry"){catalog.refresh()} else LinearProgressIndicator(Modifier.fillMaxWidth())}
            return
        }
        val visible=list.filter { a ->
            (a.label.contains(query,true) || a.id.contains(query,true)) && when(filter) {
                1 -> a.id in d.apps
                2 -> a.id !in d.apps
                else -> true
            }
        }
        if(picking) item {
            Panel {
                Line("Select all shown","${picked.size} selected"){picked=visible.map{it.id}.toSet()}
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    Button({protect(picked.toList(),true);picking=false},enabled=picked.isNotEmpty()){Text("Lock")}
                    TextButton({protect(picked.toList(),false);picking=false},enabled=picked.isNotEmpty()){Text("Unlock")}
                    TextButton({picking=false;picked=emptySet()}){Text("Done")}
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if(visible.isEmpty())item {Text(if(filter==1 && query.isEmpty()) "No locked apps yet" else "No matching apps",color=tone.onSurfaceVariant,modifier=Modifier.padding(20.dp))}
        itemsIndexed(visible,key={_,a->"app:"+a.id}) { i,a ->
            val first=if(i==0)22.dp else 0.dp
            val last=if(i==visible.lastIndex)22.dp else 0.dp
            Column(Modifier.animateItem().clip(RoundedCornerShape(first,first,last,last)).background(tone.surface)) {
                AppRow(a,d)
                if(i!=visible.lastIndex) HorizontalDivider(Modifier.padding(start=70.dp),thickness=.7.dp,color=tone.outlineVariant)
            }
        }
        if(!picking && visible.isNotEmpty())item {
            TextButton({picking=true;picked=emptySet()},Modifier.fillMaxWidth()){Text("Select multiple apps")}
        }
    }
    @OptIn(ExperimentalFoundationApi::class)
    @Composable private fun AppRow(a:Entry,d:Config) {
        fun toggle(){picked=if(a.id in picked)picked-a.id else picked+a.id}
        val on=a.id in d.apps
        val note=when {
            !on -> "Unlocked"
            a.id in d.strong -> "Strong biometric only"
            d.apps[a.id]==0 -> "Locks instantly"
            d.apps[a.id]==-1 -> "Locks on screen off"
            else -> "Locks after "+policies[d.apps[a.id]]
        }
        Row(Modifier.fillMaxWidth().heightIn(min=70.dp).padding(horizontal=14.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Row(Modifier.weight(1f).combinedClickable(onLongClick={picking=true;picked=setOf(a.id)},
                onClick={if(picking)toggle() else {selected=a;page="App settings"}})
                .padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(13.dp)) {
                AppIcon(a.id)
                Column(Modifier.weight(1f)){
                    Text(a.label,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    AnimatedContent(note,label="rule"){Text(it,color=tone.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)}
                }
            }
            if(picking)Checkbox(a.id in picked,{toggle()})
            else RockSwitch("Lock "+a.label,on){protect(listOf(a.id),it)}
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
    private val themes=listOf("System","Light","Dark","AMOLED")
    @Composable private fun Details(d:Config,screen:String) {
        val a=selected
        if(screen=="Security"){
            Column(verticalArrangement=Arrangement.spacedBy(18.dp)) {
                Panel {
                    Caption("Access")
                    Line("Android unlock",readiness()){page="Authentication"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Auto-lock","New apps • "+policies[d.grace]){page="Authentication"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Lock now","End all unlock sessions"){lockAll()}
                }
                Panel {
                    Caption("Protection")
                    Line("Monitoring",if(rock.online)"Connected" else "Off • Tap to set up"){page="Security center"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Activity history",if(d.days==0)"Off" else "Kept for ${d.days} days"){page="Activity history"}
                }
                Text("Screen off always locks all apps. Tap an app to set its own timer or require strong biometrics.",
                    style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant,modifier=Modifier.padding(horizontal=9.dp))
            }
            return
        }
        if(screen=="Settings") {
            Column(verticalArrangement=Arrangement.spacedBy(17.dp)) {
                Panel {
                    Caption("Preferences")
                    Line("Appearance",themes[d.theme]){page="Appearance"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Updates",updates.status){page="Updates"}
                }
                Panel {
                    Caption("Community")
                    Line("Support rock","Leave a one-time UPI tip"){page="Donate"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Send suggestions",feedbackAddress){
                        runCatching {startActivity(Intent(Intent.ACTION_SENDTO,"mailto:$feedbackAddress?subject=rock%20feedback".toUri()))}
                            .onFailure { message="Email $feedbackAddress using your preferred app" }
                    }
                }
                Panel {
                    Line("Replay intro"){intro=true}
                    Line("About rock","Version "+BuildConfig.VERSION_NAME){page="About rock"}
                }
            }
            return
        }
        if(screen=="Donate") { Support();return }
        if(screen=="Updates") { UpdateScreen(updates){updates.install(this)};return }
        Panel {
            when(screen) {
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
                    Text("Color mode",style=MaterialTheme.typography.titleLarge)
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
                "About rock" -> {
                    val debug=applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE!=0
                    Text("rock ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • "+if(debug)"Debug" else "Optimized")
                    Text("By suryaprabhaz • Independent of Samsung")
                    Text("Priority order is calculated on your device using app names, existing locks and optional local history. No usage-access permission is needed.")
                    Text("App locking works offline. Your selected packages, rules and optional history stay encrypted here. Android handles biometrics. Turn off accessibility to stop monitoring. Uninstall to remove data.")
                    Text("Protected content may briefly show or remain visible in Recents, notifications or multi-window mode. Disabling rock disables protection.")
                    listOf("Source" to "","Privacy" to "/blob/main/PRIVACY.md","Licenses" to "/blob/main/NOTICE.md").forEach { (name,path)->
                        Line(name){runCatching{startActivity(Intent(Intent.ACTION_VIEW,"https://github.com/suryaprabhaz/samsung-applock$path".toUri()))}.onFailure{message="Browser unavailable"}}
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
