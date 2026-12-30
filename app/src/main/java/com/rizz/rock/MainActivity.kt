package com.rizz.rock

import android.content.Intent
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

@Composable fun Panel(content:@Composable ColumnScope.()->Unit) {
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(26.dp),color=MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
@Composable fun Line(title:String, note:String="", tap:()->Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick=tap).heightIn(min=52.dp).padding(vertical=5.dp),verticalArrangement=Arrangement.Center) {
        Text(title,fontWeight=FontWeight.SemiBold,fontSize=17.sp)
        if(note.isNotEmpty()) Text(note,color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)
    }
}
@Composable fun Choices(items:List<String>,selected:Int, choose:(Int)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i,s -> FilterChip(i==selected,{choose(i)},{ Text(s) }) }
    }
}

class MainActivity:SecureActivity() {
    private val catalog by viewModels<Catalog>()
    private var open by mutableStateOf(false)
    private var page by mutableStateOf("ROCK")
    private var selected by mutableStateOf<Entry?>(null)
    private var refresh by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val d=rock.data
            val dark=d.theme>=2 || d.theme==0 && isSystemInDarkTheme()
            val scheme=if(dark) darkColorScheme(background=if(d.theme==3) Color.Black else Color(0xff101114),
                surface=Color(0xff1b1c20),primary=Color(0xffb1cfff),onPrimary=Color(0xff10284a))
                else lightColorScheme(background=Color(0xfff1f3f7),surface=Color.White,primary=Color(0xff205dc3))
            MaterialTheme(colorScheme=scheme) {
                Surface(Modifier.fillMaxSize(),color=scheme.background) {
                    val root=page=="ROCK" || !open
                    BackHandler(!root) { back() }
                    key(page,open) {
                        LazyColumn(Modifier.safeDrawingPadding().imePadding().widthIn(max=720.dp),
                            contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            item {
                                if (!root) TextButton({back()}) { Text("‹   Back") }
                                else Spacer(Modifier.height(42.dp))
                                Text(if(root) "ROCK" else page, fontSize=40.sp,lineHeight=46.sp,
                                    fontWeight=FontWeight.Bold,modifier=Modifier.padding(8.dp))
                            }
                            if(message.isNotEmpty()) item { Text(message,color=scheme.primary) }
                            when {
                                rock.broken -> item { Panel { Text("Storage unavailable. Protection may be inactive. Restart ROCK. If the key is lost, clearing app data removes all rules and history.") } }
                                !open -> item { Panel {
                                    Image(painterResource(R.drawable.mark),null,Modifier.background(Color.Black,RoundedCornerShape(20.dp)).size(72.dp))
                                    Text("Your apps. Your privacy. Your control.",style=MaterialTheme.typography.titleLarge)
                                    if(!d.ready) {
                                        Text("Select apps to cover with a secure screen. Android checks your strong biometrics or device lock. A separate ROCK PIN is optional.")
                                        Text(getString(R.string.disclosure))
                                        Text("No overlay permission needed. Brief previews, split screen and interrupted monitoring can expose content. This is a privacy aid.")
                                    }
                                    Button({authenticate("Open ROCK"){ ok,_ -> if(ok) {
                                        rock.engine.observe(packageName,false)
                                        open=true
                                        if(!d.ready) { rock.update(rock.data.copy(ready=true));page="Security center" }
                                    }}},enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text(if(d.ready)"Unlock ROCK" else "Verify and continue") }
                                    if(!keys.isDeviceSecure) Line("Set up screen lock"){ settings(Settings.ACTION_SECURITY_SETTINGS) }
                                } }
                                page=="Apps" -> apps(d)
                                page=="ROCK" -> dashboard(d)
                                else -> item { details(d) }
                            }
                        }
                    }
                }
            }
        }
    }
    override fun onResume() {
        super.onResume()
        refresh++
        catalog.refresh()
        rock.engine.observe(packageName,false)
    }
    override fun onStop() {
        open=false
        page="ROCK"
        selected=null
        super.onStop()
    }
    private fun back(){ page=if(selected!=null)"Apps" else "ROCK";selected=null;message="" }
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
    private fun LazyListScope.apps(d:Config) {
        val list=catalog.entries
        item { Text("${d.apps.size} protected") }
        if(list==null) { item { Text(if(catalog.error)"Could not load apps" else "Loading apps…") };return }
        items(list,key={it.id}) { a -> AppRow(a,d) }
    }
    @Composable private fun AppRow(a:Entry,d:Config) {
        Surface(shape=RoundedCornerShape(22.dp)) {
            Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                AppIcon(a.id)
                Box(Modifier.weight(1f)) { Line(a.label,a.id){ selected=a;page="App settings" } }
                Switch(a.id in d.apps,{protect(listOf(a.id),it)})
            }
        }
    }
    private fun LazyListScope.dashboard(d:Config) {
        item { Panel {
            Text(if(rock.online)"Monitor connected" else "Monitoring off",style=MaterialTheme.typography.titleLarge)
            Button({page="Apps"},Modifier.fillMaxWidth()){Text("Manage apps • ${d.apps.size} protected")}
            Line("Lock all sessions"){rock.reset();open=false}
        } }
        item { Panel { listOf("Authentication","Security center","Activity history","Appearance","About").forEach { name -> Line(name){ page=name } } } }
    }
    @Composable private fun details(d:Config) {
        Panel { Line("Accessibility",getString(R.string.disclosure)){settings(Settings.ACTION_ACCESSIBILITY_SETTINGS)} }
    }
}
