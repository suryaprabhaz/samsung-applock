package com.rizz.rock

import android.content.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.content.edit
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.*
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*
import java.security.SecureRandom
import java.text.DateFormat
import java.util.Date

fun stamp(t:Long)=if(t==0L) "None yet" else DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(t))

class MainActivity:SecureActivity() {
    private val catalog by viewModels<Catalog>()
    private val updates by viewModels<Updates>()
    private val welcome by lazy {getSharedPreferences("welcome",MODE_PRIVATE)}
    private var authenticatedAt by mutableLongStateOf(-1)
    private var open:Boolean
        get()=authenticatedAt==rock.managementEpoch
        set(value) { authenticatedAt=if(value) rock.managementEpoch else -1 }
    private var intro by mutableStateOf(false)
    private var page:String
        get()=catalog.page
        set(value) { catalog.page=value }
    private var selected:String?
        get()=catalog.selected
        set(value) { catalog.selected=value }
    private var refresh by mutableIntStateOf(0)
    private var attempted=false
    private var topResumed=false
    private val payment=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        catalog.donation.returned(result.resultCode==RESULT_CANCELED,
            runCatching { result.data?.getStringExtra("response")?.take(1024) }.getOrNull())
    }
    private val packages=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent) {
            val id=intent.data?.schemeSpecificPart ?: return
            rock.labels.remove(id)
            if(intent.action==Intent.ACTION_PACKAGE_REMOVED && intent.getBooleanExtra(Intent.EXTRA_REPLACING,false)) return
            catalog.refresh()
        }
    }
    private val tabs=listOf("Apps","Security","Settings")

    fun canInstall()=open && !busy && !isFinishing && !isDestroyed && awake && page=="Updates"
    private fun login() {
        if(busy || open || rock.loading || rock.broken || rock.readOnly || !keys.isDeviceSecure || !awake) return
        attempted=true
        authenticate("Unlock rock"){ok,_ ->
            if(ok && !isFinishing && !isDestroyed) {
                rock.enterManagement?.invoke()
                rock.engine.observe(packageName,false)
                intro=!rock.data.ready && welcome.getInt("version",0)==0
                open=true
            }
        }
    }
    private fun enter(support:Boolean=false) {
        welcome.edit {putInt("version",BuildConfig.VERSION_CODE)}
        val newUser=!rock.data.ready
        if(newUser) rock.update(rock.data.copy(ready=true))
        page=when {support->"Donate";newUser->"Security center";else->"Apps"}
        intro=false
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        // Only navigation, never authorization, credential inputs or PINs.
        if(savedInstanceState!=null && catalog.scroll.isEmpty()) {
            page=savedInstanceState.getString("destination") ?: "Apps"
            selected=savedInstanceState.getString("selection")
            catalog.scroll[page]=LazyListState(savedInstanceState.getInt("position"),savedInstanceState.getInt("offset"))
        }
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
                    rock.loading -> Box(Modifier.fillMaxSize().background(tone.background),
                        contentAlignment=Alignment.Center) { CircularProgressIndicator() }
                    rock.broken || rock.readOnly -> Box(Modifier.fillMaxSize().background(tone.background).safeDrawingPadding().padding(30.dp),
                        contentAlignment=Alignment.Center) {
                        Column {
                            Text(if(rock.readOnly) "Could not save changes. Last saved rules remain active when monitoring is connected. PIN access is paused. Restart ROCK."
                                else "Cannot read protected settings. Monitoring is unavailable. Unlock your phone and retry. Do not clear app data.")
                            if(rock.broken) TextButton({
                                rock.retryVault()
                                attempted=false;catalog.refresh()
                                lifecycleScope.launch {
                                    rock.awaitRules()
                                    if(lifecycle.currentState==androidx.lifecycle.Lifecycle.State.RESUMED) login()
                                }
                            }) { Text("Retry") }
                        }
                    }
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
        LaunchedEffect(updates.automatic) {
            if(updates.automatic) {
                lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                    while(isActive) {
                        updates.check()
                        delay(checkInterval)
                    }
                }
            }
        }
        if(updates.banner && page!="Updates" && !busy) {
            val later={ updates.dismiss(false) }
            AlertDialog(
                onDismissRequest=later,
                title={ Text("ROCK ${updates.release?.tag} available") },
                text={ Text(updates.status) },
                confirmButton={ TextButton({ later();page="Updates" }) { Text("View update") } },
                dismissButton={ TextButton(later) { Text("Remind me tomorrow") } }
            )
        }
        val dock=(page in tabs || page=="Donate") && !WindowInsets.isImeVisible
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
                LazyColumn(Modifier.fillMaxSize(),state=catalog.scroll.getOrPut(screen){ LazyListState() },contentPadding=PaddingValues(start=17.dp,end=17.dp,top=20.dp,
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
                    Dock(if(page=="Donate") "Settings" else page){page=it;selected=null;message="";picking=false;picked=emptySet()}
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
                    val n=catalog.entries?.count { it.id in d.apps } ?: d.apps.size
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
                if(screen!="Donate") Text(screen,style=MaterialTheme.typography.headlineSmall)
            }
        }
    }
    private fun lockAll() {
        rock.reset()
        open=false
        attempted=true
        message="All sessions locked"
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("destination",page)
        outState.putString("selection",selected)
        catalog.scroll[page]?.let {
            outState.putInt("position",it.firstVisibleItemIndex)
            outState.putInt("offset",it.firstVisibleItemScrollOffset)
        }
        super.onSaveInstanceState(outState)
    }
    override fun onPostResume() {
        super.onPostResume()
        if(!attempted && !open && !busy) lifecycleScope.launch(Dispatchers.Main) {
            rock.awaitRules()
            if(!attempted && !isFinishing && !isDestroyed && lifecycle.currentState==androidx.lifecycle.Lifecycle.State.RESUMED) login()
        }
    }
    // Popups can pause us without hiding this activity. Only a stopped
    // activity or a sustained handoff in split screen ends management access.
    private val handoff=Runnable {
        // Keep the authenticated manager alive across short task-focus changes.
        // Only a prolonged loss of top-resumed state in split screen closes it.
        if(isInMultiWindowMode && !busy && !topResumed) {
            open=false
            attempted=false
        }
    }
    override fun onTopResumedActivityChanged(isTopResumedActivity:Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        topResumed=isTopResumedActivity
        window.decorView.removeCallbacks(handoff)
        if(isTopResumedActivity) {
            if(!attempted && !open && !busy && !isFinishing) login()
        } else if(isInMultiWindowMode && open) window.decorView.postDelayed(handoff,1200)
    }
    override fun onResume() {
        super.onResume()
        window.decorView.removeCallbacks(handoff)
        if(!rock.loading && !rock.broken) rock.places.refresh()
        refresh++

        if(rock.engine.request==null) {
            rock.enterManagement?.invoke()
            rock.engine.observe(packageName,false)
        }
    }
    override fun onStart() {
        super.onStart()
        catalog.refresh()
        val filter=IntentFilter().apply {
            addDataScheme("package")
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
        }
        ContextCompat.registerReceiver(this,packages,filter,ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    override fun onStop() {
        window.decorView.removeCallbacks(handoff)
        open=false
        unregisterReceiver(packages)
        super.onStop()
        if(!busy) attempted=false
        message=""
    }
    private fun back(){
        page=when(page) {
            "App settings"->"Apps"
            "Updates","Donate","About rock","Appearance"->"Settings"
            "Authentication","Security center","Activity history","Lock profiles","Payment apps"->"Security"
            else->"Apps"
        }
        selected=null
        message=""
    }
    private fun settings(action:String) {
        runCatching { startActivity(Intent(action)) }.onFailure { message="Open Android Settings manually" }
    }
    private fun change(title:String,block:()->Unit) {
        val profile=rock.data.profile
        authenticate(title){ ok,_ ->
            if(ok && profile==rock.data.profile) {open=true;block()}
        }
    }
    private fun protect(ids:List<String>,enable:Boolean) {
        val commit=commit@{
            val d=rock.data
            if(enable && ids.any { id->catalog.entries?.none { it.id==id }!=false }) return@commit
            rock.policy(d.copy(apps=if(enable) ids.associateWith { d.grace }+d.apps else d.apps-ids.toSet(),
                face=if(enable)d.face else d.face-ids.toSet(),
                strong=if(enable)d.strong else d.strong-ids.toSet()))
            rock.log(if(enable)"Protection enabled" else "Protection disabled",ids.singleOrNull()?:"${ids.size} apps")
        }
        if(enable) commit() else change("Remove protection",commit)
    }
    private var query:String
        get()=catalog.query
        set(value) { catalog.query=value }
    private var filter:Int
        get()=catalog.filter
        set(value) { catalog.filter=value }
    private var picking:Boolean
        get()=catalog.picking
        set(value) { catalog.picking=value }
    private var picked:Set<String>
        get()=catalog.picked
        set(value) { catalog.picked=value }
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
            var menu by remember {mutableStateOf(false)}
            Box {
                IconButton({menu=true}) {
                    Symbol(R.drawable.ic_filter,"Sort and filter",20,if(catalog.alphabetic || catalog.source!=0) tone.primary else tone.onSurfaceVariant)
                }
                DropdownMenu(menu,{menu=false}) {
                    listOf("Priority","A–Z","All apps","User apps","System apps").forEachIndexed { i,name ->
                        if(i==2) HorizontalDivider()
                        val active=if(i<2) catalog.alphabetic==(i==1) else catalog.source==i-2
                        DropdownMenuItem({Text(if(active)"✓  $name" else name)},{
                            if(i<2) catalog.alphabetic=i==1 else catalog.source=i-2
                            menu=false
                        })
                    }
                }
            }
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
        val list=catalog.entries
        if(list==null) {
            item {if(catalog.error)Line("Couldn’t load apps","Tap to retry"){catalog.refresh()} else LinearProgressIndicator(Modifier.fillMaxWidth())}
            return
        }
        if(catalog.error) item { Line("Refresh failed","Showing previous apps • Retry"){catalog.refresh()} }
        val visible=list.filter { a ->
            (catalog.source==0 || a.system==(catalog.source==2)) &&
            (a.label.contains(query,true) || a.id.contains(query,true)) && when(filter) {
                1 -> a.id in d.apps
                2 -> a.id !in d.apps
                else -> true
            }
        }.let { if(catalog.alphabetic) it.sortedBy { entry -> entry.label.lowercase() } else it }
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
            !rock.online -> "Monitoring off"
            d.mode(a.id)!=AuthMode.STANDARD -> d.mode(a.id).label
            else -> relockLabel(d.apps.getValue(a.id),rock.places.confirmed.value)
        }
        Row(Modifier.fillMaxWidth().heightIn(min=70.dp).padding(horizontal=14.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Row(Modifier.weight(1f).combinedClickable(onLongClick={picking=true;picked=setOf(a.id)},
                onClick={if(picking)toggle() else {selected=a.id;page="App settings"}})
                .padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(13.dp)) {
                AppIcon(a.id,a.updated)
                Column(Modifier.weight(1f)){
                    Text(a.label,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    AnimatedContent(note,label="rule"){Text(it,color=tone.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)}
                }
            }
            if(picking)Checkbox(a.id in picked,{toggle()})
            else RockSwitch("Lock "+a.label,on){protect(listOf(a.id),it)}
        }
    }
    @Composable private fun readiness():String = remember(refresh) {
        when(biometry()){
            0 -> "Strong biometrics ready"
            11 -> "No strong biometric enrolled"
            12 -> "No compatible biometric sensor"
            1 -> "Sensor unavailable"
            else -> "Strong biometrics unavailable"
        }
    }
    @Composable private fun Timing(seconds:Int) {
        val safe=rock.places.confirmed.value && rock.places.trusted()
        val status=when {
            !rock.online -> "Monitoring is off. Enable ROCK in Accessibility to protect apps."
            safe -> "Inside a saved location • "+relockLabel(seconds,true)
            else -> "Locks immediately on leaving. Timers apply only when Home or Hostel is confirmed."
        }
        Text(status,style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant)
    }
    private val themes=listOf("System","Light","Dark","AMOLED")
    @Composable private fun Details(d:Config,screen:String) {
        val a=catalog.entries?.find { it.id==selected }
        if(screen=="Security"){
            Column(verticalArrangement=Arrangement.spacedBy(18.dp)) {
                Panel {
                    Caption("Access")
                    Line("Android unlock",readiness()){page="Authentication"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Relock timing",if(rock.online) relockLabel(d.grace,rock.places.confirmed.value) else "Monitoring off"){page="Authentication"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Lock now","End all unlock sessions"){lockAll()}
                }
                Panel {
                    Caption("Protection")
                    Line("Lock profiles",profileNames[d.profile]+" • "+d.apps.size+" apps"){page="Lock profiles"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Payment apps","Check compatibility"){page="Payment apps"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Monitoring",if(rock.online)"Connected" else "Off • Tap to set up"){page="Security center"}
                    HorizontalDivider(color=tone.outlineVariant)
                    Line("Activity history",if(d.days==0)"Off" else "Kept for ${d.days} days"){page="Activity history"}
                }
                Text("Screen off always locks all apps. Tap an app to choose its timer and authentication method.",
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
                VoluntaryAd()
            }
            return
        }
        if(screen=="Donate") {
            Support(catalog.donation) { uri ->
                payment.launch(Intent(Intent.ACTION_VIEW,uri))
            }
            return
        }
        if(screen=="Updates") { UpdateScreen(updates){updates.install(this)};return }
        Panel {
            when(screen) {
                "App settings" -> if(a!=null) {
                    AppIcon(a.id,a.updated)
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
                        Text("Timer at Home or Hostel")
                        Timing(d.apps.getValue(id))
                        Choices(policies.values.toList(),policies.keys.indexOf(d.apps[id])) { i ->
                            change("Change relock time"){if(id in rock.data.apps) rock.policy(rock.data.copy(apps=rock.data.apps+(id to policies.keys.elementAt(i))))}
                        }
                        Text("Authentication")
                        Column(Modifier.selectableGroup()) {
                            AuthMode.entries.forEach { mode ->
                                val selected=d.mode(id)==mode
                                Row(Modifier.fillMaxWidth().heightIn(min=48.dp).selectable(
                                    selected=selected,role=androidx.compose.ui.semantics.Role.RadioButton,
                                    onClick={
                                        if(!selected) {
                                            if(!mode.fallback && biometry(mode)!=0) message="No eligible biometric available"
                                            else change("Change authentication"){
                                                if(id in rock.data.apps) rock.policy(rock.data.withMode(id,mode))
                                            }
                                        }
                                    }).padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                                    RadioButton(selected,null)
                                    Column(Modifier.padding(start=12.dp)) {
                                        Text(mode.label)
                                        Text(mode.detail,style=MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
                "Lock profiles" -> {
                    Text("Each profile has its own protected apps, biometric rules and relock times. A new profile starts with your current rules. Switching ends all sessions.")
                    profileNames.forEachIndexed { i,name ->
                        fun count(n:Int)="$n "+if(n==1)"rule" else "rules"
                        val n=d.saved[i]?.apps?.size
                        Line(name,when { i==d.profile -> "Active • ${count(d.apps.size)}"
                            n==null -> "Create from ${profileNames[d.profile]}"
                            else -> "Switch to ${count(n)}" }) {
                            if(i!=d.profile) change("Switch to $name") {
                                rock.policy(rock.data.activate(i))
                                picked=emptySet()
                                picking=false
                                catalog.refresh()
                            }
                        }
                    }
                    val available=catalog.entries?.map { it.id }?.toSet()
                    if(available!=null && !catalog.error) {
                        val hidden=d.apps.keys-available
                        if(hidden.isNotEmpty()) Caption("Not currently launchable • rules retained")
                        hidden.forEach { id -> Line(id,"Remove this rule"){protect(listOf(id),false)} }
                    }
                }
                "Payment apps" -> {
                    Text("Some banks and UPI apps restrict active accessibility services. Removing the payment app from your lock list leaves the service running.")
                    Text("Turning off rock stops monitoring for every app. Your rules stay on this device. Enable rock again in Android Accessibility after paying.")
                    if(rock.online) Line("Turn off rock monitoring","Requires device verification") {
                        change("Turn off all monitoring") {
                            rock.stopMonitoring?.invoke()
                            rock.reset()
                        }
                    }
                    Line("Accessibility settings",if(rock.online)"Monitoring is on" else "Monitoring is off"){settings(Settings.ACTION_ACCESSIBILITY_SETTINGS)}
                    Text("Always follow the payment app’s instructions. rock cannot override its safety checks.")
                }
                "Security center" -> {
                    Text(if(rock.online)"Connected" else "Monitoring unavailable",style=MaterialTheme.typography.titleLarge)
                    Line("Accessibility",getString(R.string.disclosure)){settings(Settings.ACTION_ACCESSIBILITY_SETTINGS)}
                    Text("To restart, switch rock off and on there. No overlay permission is required.")
                    Text(if(rock.last==0L) "Waiting for the first app switch" else "Last app switch • "+stamp(rock.last))
                    Text("Add Lock rock from the Quick Settings tile editor to clear all unlock sessions.")
                    Line("Run diagnostics",readiness()){
                        refresh++
                        val component=ComponentName(this@MainActivity,Monitor::class.java)
                        val enabled=runCatching {
                            Settings.Secure.getString(contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                                ?.split(':')?.any { ComponentName.unflattenFromString(it)==component }==true
                        }.getOrDefault(false)
                        message=when {
                            !keys.isDeviceSecure -> "Set a secure screen lock."
                            rock.online -> "Connected • Cover launch errors: ${rock.launchFailures} • "+
                                if(rock.places.trusted()) "Location grace available" else "Strict relocking"
                            enabled -> "Enabled but disconnected. Check battery restrictions and reconnect in Accessibility."
                            else -> "Enable ROCK in Accessibility."
                        }
                    }
                    val recoveryEnabled=remember(refresh) { canCheckSwitches() }
                    Line("Rapid switch recovery",if(recoveryEnabled)
                        "On • Tap to manage Usage Access" else
                        "Optional • Android Usage Access lets ROCK check the last 4 seconds after rapid switches. No usage history is saved.") {
                        runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,"package:$packageName".toUri())) }
                            .onFailure { settings(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
                    }
                    Line("Battery settings","On Galaxy, check Background usage limits and remove rock from sleeping apps if monitoring stops."){settings(Settings.ACTION_BATTERY_SAVER_SETTINGS)}
                    Line("Clear this profile","Remove all rules from ${profileNames[d.profile]} after verification"){protect(d.apps.keys.toList(),false)}
                }
                "Authentication" -> {
                    Line(readiness(),"Manage screen lock and enrollment in Android Settings"){settings(Settings.ACTION_SECURITY_SETTINGS)}
                    Text("Standard mode accepts a strong biometric or device credential. If enabled, your rock PIN can also unlock standard apps. Only Android authentication can change security settings.")
                    Text("Default timer at Home or Hostel",fontWeight=FontWeight.Bold)
                    Timing(d.grace)
                    Choices(policies.values.toList(),policies.keys.indexOf(d.grace)){i->
                        change("Change default relock"){rock.policy(rock.data.copy(grace=policies.keys.elementAt(i)))}
                    }
                    Text("Screen off always locks all apps. After three incorrect PINs, delays double from 5 seconds to 640 seconds.")
                    if(!rock.places.permitted()) {
                        Line("Set up Home or Hostel","Optional. Allow precise location all the time in App permissions. Locations stay on this phone.") {
                            runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,"package:$packageName".toUri())) }
                                .onFailure { message="Open ROCK permissions in Android Settings" }
                        }
                    }
                    if(rock.places.permitted() || d.places.isNotEmpty()) {
                        for(name in listOf("Home","Hostel")) {
                            val saved=name in d.places
                            if(saved || rock.places.permitted()) Line(name,if(saved) "Remove location" else "Use current location") {
                                change(if(saved) "Remove $name" else "Set $name here") {
                                    lifecycleScope.launch {
                                        val point=if(saved) null else rock.places.current()
                                        if(!open || rock.data.places!=d.places) return@launch
                                        if(!saved && point==null) message="Precise location unavailable"
                                        else {
                                            val places=if(point==null) d.places-name else d.places+(name to point)
                                            rock.policy(rock.data.copy(places=places))
                                            rock.places.refresh()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    PinSetup(d)
                }
                "Appearance" -> {
                    Text("Color mode",style=MaterialTheme.typography.titleLarge)
                    themes.forEachIndexed { i,t -> Line(t,if(d.theme==i)"Selected" else ""){rock.update(rock.data.copy(theme=i))} }
                    HorizontalDivider(color=tone.outlineVariant)
                    LauncherIcons()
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
                    val kind=catalog.historyFilter
                    val kinds=listOf("All","Monitor","Protection","Unlocked","Authentication","Cancelled")
                    Choices(kinds,kind){catalog.historyFilter=it}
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
                    Text("This preview is free. There are no subscriptions, renewals or paid icons. UPI tips are optional.")
                    Text("By suryaprabhaz • Independent of Samsung")
                    Text("Priority order is calculated on your device using app names, existing locks and optional local history. No usage-access permission is needed.")
                    Text("GitHub checks for updates after unlock. Turn this off in Settings → Updates. Android requests your approval before installation.")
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
                    val epoch=rock.managementEpoch
                    val original=rock.data.hash
                    val credentials=withContext(Dispatchers.Default) {
                        runCatching {
                            val salt=SecureRandom().generateSeed(16)
                            Pin.derive(value,salt).encode() to salt.encode()
                        }.getOrNull()
                    }
                    if(!open || epoch!=rock.managementEpoch || original!=rock.data.hash) return@launch
                    if(credentials==null) { message="PIN unavailable. Try again.";return@launch }
                    val saved=rock.policy(rock.data.copy(hash=credentials.first,salt=credentials.second,failures=0,until=0,boot=rock.boot)).await()
                    if(saved) message="PIN configured"
                }
            }
        },enabled=!busy && Pin.valid(first) && first==second){Text("Verify and save")}
        if(d.hash.isNotEmpty()) Line("Remove PIN","Recover with your device credential"){
            change("Remove rock PIN"){rock.policy(rock.data.copy(hash="",salt="",failures=0,until=0))}
        }
    }
}
