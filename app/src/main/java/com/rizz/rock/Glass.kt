package com.rizz.rock

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

val ocean=Color(0xff2059ed)
val mint=Color(0xff62efd8)
val ink=Color(0xff101f40)

@Composable fun Aurora(black:Boolean=false,content:@Composable BoxScope.()->Unit) {
    val base=MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(base)) {
        if (!black) {
            Box(Modifier.fillMaxWidth().height(350.dp).background(Brush.verticalGradient(listOf(
                MaterialTheme.colorScheme.primary.copy(alpha=.12f),Color.Transparent))))
            Box(Modifier.align(Alignment.TopEnd).offset(60.dp,(-88).dp).size(300.dp)
                .blur(55.dp,BlurredEdgeTreatment.Unbounded).background(Brush.radialGradient(listOf(
                    mint.copy(alpha=.26f),Color.Transparent))))
        }
        content()
    }
}
@Composable fun Dock(page:String,choose:(String)->Unit) {
    val tabs=listOf("rock","Apps","Activity history","Settings")
    val names=listOf("Home","Apps","History","Settings")
    val symbols=listOf(R.drawable.ic_home,R.drawable.ic_grid,R.drawable.ic_time,R.drawable.ic_tune)
    val current=when(page) {
        "App settings" -> "Apps"
        in tabs -> page
        else -> "Settings"
    }
    val shape=RoundedCornerShape(38.dp)
    val colors=MaterialTheme.colorScheme
    Box(Modifier.padding(horizontal=16.dp,vertical=12.dp).widthIn(max=510.dp)
        .shadow(18.dp,shape).clip(shape).background(colors.surface.copy(alpha=.93f))
        .border(1.dp,Color.White.copy(alpha=.24f),shape)) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth(.8f).height(40.dp)
            .blur(25.dp).background(colors.primary.copy(alpha=.08f),CircleShape))
        Row(Modifier.fillMaxWidth().padding(6.dp)) {
            tabs.forEachIndexed { i,t ->
                val active=current==t
                Column(Modifier.weight(1f).clip(shape)
                    .background(if(active) colors.primary.copy(.14f) else Color.Transparent)
                    .semantics { selected=active }.clickable(role=Role.Tab){choose(t)}.padding(vertical=9.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    val tone=if(active) colors.primary else colors.onSurfaceVariant
                    Icon(painterResource(symbols[i]),null,Modifier.size(22.dp),tint=tone)
                    Text(names[i],fontSize=12.sp,lineHeight=17.sp,fontWeight=FontWeight.SemiBold,color=tone)
                }
            }
        }
    }
}
@Composable fun SummaryCard(online:Boolean,count:Int,ready:String,manage:()->Unit,lock:()->Unit) {
    val shape=RoundedCornerShape(32.dp)
    Box(Modifier.fillMaxWidth().clip(shape).background(Brush.linearGradient(
        listOf(Color(0xff14244b),Color(0xff19489b),Color(0xff2164c6)))).border(1.dp,Color.White.copy(.26f),shape)) {
        Box(Modifier.align(Alignment.TopEnd).offset(48.dp,(-26).dp).size(190.dp)
            .blur(36.dp).background(Brush.radialGradient(listOf(mint.copy(.54f),Color.Transparent))))
        Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(if(online) mint else Color(0xffffc788),CircleShape))
                Text(if(online)"Monitoring on" else "Monitoring off",Modifier.padding(start=9.dp),color=Color.White,fontWeight=FontWeight.SemiBold)
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$count",fontSize=56.sp,lineHeight=60.sp,color=Color.White,fontWeight=FontWeight.Bold)
                    Text(if(count==1)"app selected" else "apps selected",color=Color.White,fontSize=18.sp)
                }
                Image(painterResource(R.drawable.mark),null,Modifier.size(110.dp))
            }
            Text(ready,color=Color(0xffddedff),style=MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(manage,Modifier.weight(1.25f).heightIn(min=50.dp),colors=ButtonDefaults.buttonColors(Color.White,ink),
                    contentPadding=PaddingValues(9.dp)){Text("Manage apps")}
                OutlinedButton(lock,Modifier.weight(1f).heightIn(min=50.dp),colors=ButtonDefaults.outlinedButtonColors(Color.White.copy(.11f),Color.White),
                    border=BorderStroke(1.dp,Color.White.copy(.32f)),contentPadding=PaddingValues(9.dp)){Text("Lock all")}
            }
        }
    }
}
@Composable fun Panel(content:@Composable ColumnScope.()->Unit) {
    val colors=MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(27.dp),color=colors.surface.copy(alpha=.94f),
        border=BorderStroke(1.dp,colors.onSurface.copy(alpha=.055f))) {
        Column(Modifier.padding(horizontal=18.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}
@Composable fun Line(title:String,note:String="",tap:()->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick=tap)
        .heightIn(min=58.dp).padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title,fontWeight=FontWeight.SemiBold,fontSize=17.sp,lineHeight=23.sp)
            if(note.isNotEmpty()) Text(note,color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)
        }
        Icon(painterResource(R.drawable.ic_next),null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant.copy(.65f))
    }
}
@Composable fun Choices(items:List<String>,selected:Int,choose:(Int)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        items.forEachIndexed { i,s -> FilterChip(i==selected,{choose(i)},{Text(s)},shape=CircleShape,
            colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primary,
                selectedLabelColor=MaterialTheme.colorScheme.onPrimary)) }
    }
}
