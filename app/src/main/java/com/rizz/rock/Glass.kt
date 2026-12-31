package com.rizz.rock

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

val Blue=Color(0xff0a84ff)
val Slate=Color(0xff1c1c1e)
val Glass=Color(0xff2c2c2e)
val Muted=Color(0xffababB3)
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val face=FontFamily(*listOf(400,500,600,700,800).map { n ->
    Font(R.font.manrope,weight=FontWeight(n),variationSettings=FontVariation.Settings(FontVariation.weight(n)))
}.toTypedArray())
private fun style(size:Int,line:Int,weight:Int=500,spacing:Float=0f)=TextStyle(
    fontFamily=face,fontSize=size.sp,lineHeight=line.sp,fontWeight=FontWeight(weight),letterSpacing=spacing.sp)
private val type=Typography(
    displayLarge=style(46,54,800,-2f),headlineLarge=style(34,42,800,-1.3f),
    headlineMedium=style(27,35,800,-.9f),headlineSmall=style(23,30,700,-.6f),
    titleLarge=style(20,26,700,-.45f),titleMedium=style(16,22,700,-.2f),
    bodyLarge=style(16,23),bodyMedium=style(14,20),bodySmall=style(12,17),
    labelLarge=style(15,21,700),labelMedium=style(13,18,600),labelSmall=style(11,15,700))
val tone @Composable get()=MaterialTheme.colorScheme
@Composable fun RockTheme(mode:Int=3,content:@Composable ()->Unit) {
    val dark=mode>=2 || mode==0 && isSystemInDarkTheme()
    val scheme=if(dark) darkColorScheme(
        primary=Blue,onPrimary=Color.White,background=if(mode==3)Color.Black else Color(0xff0d0e11),
        onBackground=Color.White,surface=Slate,onSurface=Color.White,surfaceVariant=Glass,onSurfaceVariant=Muted,
        outline=Color(0xff55555b),outlineVariant=Color(0xff37373b),primaryContainer=Color(0xff102641))
    else lightColorScheme(primary=Color(0xff006adb),onPrimary=Color.White,background=Color(0xfff2f3f7),
        onBackground=Color(0xff141418),surface=Color.White,onSurface=Color(0xff121216),
        surfaceVariant=Color(0xffe5e6ed),onSurfaceVariant=Color(0xff62636c),outlineVariant=Color(0xffdcdde2))
    MaterialTheme(colorScheme=scheme,typography=type) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground,content=content)
    }
}
@Composable fun Symbol(id:Int,label:String?=null,size:Int=22,tint:Color=LocalContentColor.current) {
    Icon(painterResource(id),label,Modifier.size(size.dp),tint=tint)
}
@Composable fun Orb(id:Int,label:String,action:()->Unit) {
    IconButton(action,Modifier.size(48.dp)) {
        Box(Modifier.size(41.dp).background(tone.surface,CircleShape).border(1.dp,tone.onSurface.copy(.065f),CircleShape),
            contentAlignment=Alignment.Center){Symbol(id,label,21)}
    }
}
@Composable fun Dock(page:String,choose:(String)->Unit) {
    val tabs=listOf("Apps","Security","Settings")
    val icons=listOf(R.drawable.ic_apps,R.drawable.ic_shield,R.drawable.ic_gear)
    val shape=RoundedCornerShape(40.dp)
    val haptic=LocalHapticFeedback.current
    val index=tabs.indexOf(page).coerceAtLeast(0)
    val position by animateFloatAsState(index.toFloat(),spring(.78f,420f),label="slide")
    Box(Modifier.padding(horizontal=26.dp,vertical=13.dp).widthIn(max=410.dp)
        .shadow(16.dp,shape).clip(shape).background(tone.surface.copy(alpha=.95f))
        .background(Brush.verticalGradient(listOf(Color.White.copy(.05f),Color.Transparent)))
        .border(1.dp,tone.onSurface.copy(.12f),shape).padding(6.dp)) {
        val fill=tone.onSurface.copy(.085f)
        Box(Modifier.fillMaxWidth().drawBehind {
            val w=size.width/3
            val x=if(layoutDirection==LayoutDirection.Ltr)position else 2f-position
            drawRoundRect(fill,androidx.compose.ui.geometry.Offset(x*w,0f),
                androidx.compose.ui.geometry.Size(w,size.height),androidx.compose.ui.geometry.CornerRadius(size.height/2))
        }) {
            Row(Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { i,t ->
                    val active=i==index
                    val color by animateColorAsState(if(active)tone.primary else tone.onSurfaceVariant,label="tab")
                    val scale by animateFloatAsState(if(active)1.08f else 1f,spring(.5f),label="pulse")
                    Column(Modifier.weight(1f).clip(shape).semantics {selected=active}
                        .clickable(role=Role.Tab){if(!active){haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);choose(t)}}
                        .padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        Box(Modifier.scale(scale)) { Symbol(icons[i],size=21,tint=color) }
                        Spacer(Modifier.height(3.dp))
                        Text(t,style=type.labelSmall,color=color)
                    }
                }
            }
        }
    }
}
@Composable fun Panel(content:@Composable ColumnScope.()->Unit) {
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),color=tone.surface,
        border=BorderStroke(1.dp,tone.onSurface.copy(.045f))) {
        Column(Modifier.padding(horizontal=17.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(5.dp),content=content)
    }
}
@Composable fun Caption(text:String) {
    Text(text,style=type.labelMedium,color=tone.onSurfaceVariant,modifier=Modifier.padding(start=3.dp,top=5.dp,bottom=2.dp))
}
@Composable fun Line(title:String,note:String="",tap:()->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick=tap)
        .heightIn(min=54.dp).padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title,style=type.titleMedium)
            if(note.isNotEmpty()) Text(note,color=tone.onSurfaceVariant,style=type.bodyMedium)
        }
        Symbol(R.drawable.ic_next,size=16,tint=tone.onSurfaceVariant)
    }
}
@Composable fun Toggle(title:String,note:String,enabled:Boolean,available:Boolean=true,change:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=58.dp).toggleable(enabled,available,Role.Switch,onValueChange=change).padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title,style=type.titleMedium)
            if(note.isNotBlank()) Text(note,style=type.bodyMedium,color=tone.onSurfaceVariant)
        }
        Switch(enabled,null,enabled=available,modifier=Modifier.clearAndSetSemantics {})
    }
}
@Composable fun RockSwitch(label:String,on:Boolean,enabled:Boolean=true,change:(Boolean)->Unit) {
    Switch(on,change,enabled=enabled,modifier=Modifier.semantics{contentDescription=label},
        colors=SwitchDefaults.colors(checkedTrackColor=tone.primary,checkedThumbColor=Color.White,
            uncheckedTrackColor=tone.outline.copy(.58f),uncheckedBorderColor=Color.Transparent,uncheckedThumbColor=Color.White))
}
@Composable fun Choices(items:List<String>,selected:Int,choose:(Int)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        items.forEachIndexed { i,s -> FilterChip(i==selected,{choose(i)},{Text(s,style=type.labelMedium)},shape=CircleShape,
            colors=FilterChipDefaults.filterChipColors(selectedContainerColor=tone.primary,selectedLabelColor=Color.White)) }
    }
}
@Composable fun Segments(items:List<String>,selected:Int,choose:(Int)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i,s ->
            val active=i==selected
            val bg by animateColorAsState(if(active)tone.primary else tone.surface,label="filter")
            Box(Modifier.weight(1f).heightIn(min=48.dp).clip(CircleShape).clickable{choose(i)}
                .padding(vertical=5.dp).background(bg,CircleShape).semantics{this.selected=active}
                .padding(horizontal=6.dp,vertical=9.dp),contentAlignment=Alignment.Center) {
                Text(s,style=type.labelMedium,color=if(active)Color.White else tone.onSurfaceVariant)
            }
        }
    }
}
