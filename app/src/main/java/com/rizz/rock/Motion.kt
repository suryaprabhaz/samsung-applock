package com.rizz.rock

import android.animation.ValueAnimator
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.*

private fun Float.section(start:Float,end:Float)=((this-start)/(end-start)).coerceIn(0f,1f)
private fun ease(v:Float)=FastOutSlowInEasing.transform(v)
private fun DrawScope.spark(at:Offset,r:Float,alpha:Float) {
    val p=Path().apply {
        moveTo(at.x,at.y-r)
        for(i in 0..3) {
            val a=(i*PI/2).toFloat()
            quadraticTo(at.x+r*.12f*cos(a-.785f),at.y+r*.12f*sin(a-.785f),at.x+r*cos(a),at.y+r*sin(a))
        }
        close()
    }
    drawPath(p,Color.White.copy(alpha))
}

// Independent metal body and shackle. The specular highlight travels over the bevel on closure.
@Composable fun ChromeLock(progress:Float,modifier:Modifier=Modifier) {
    Canvas(modifier) {
        val p=progress
        val u=size.minDimension/260
        val turn=ease(p.section(.06f,.36f))
        val latch=ease(p.section(.36f,.53f))
        val impact=p.section(.5f,.75f)
        val bounce=sin(impact*3*PI).toFloat()*(1f-impact)*5
        val flash=sin(p.section(.43f,.72f)*PI).toFloat().coerceAtLeast(0f)
        val sweep=p.section(.51f,.94f)
        translate(center.x-130,center.y-130) {
            scale(u,Offset(130f,130f)) {
                drawCircle(Brush.radialGradient(listOf(Blue.copy(.36f+.24f*flash),Color.Transparent),
                    Offset(135f,145f),127f),127f,Offset(135f,145f))
                rotate(-14f*(1-turn),Offset(130f,130f)) {
                    translate(0f,26f*(1-turn)+bounce) {
                        scale(.78f+.22f*turn,Offset(130f,130f)) {
                            val y=70f-29f*(1-latch)
                            val hook=Path().apply {
                                moveTo(96f,134f)
                                lineTo(96f,y+16)
                                cubicTo(96f,y-32,164f,y-32,164f,y+16)
                                lineTo(164f,120f-33*(1-latch))
                            }
                            drawPath(hook,Color(0xff111924),style=Stroke(19f,cap=StrokeCap.Round))
                            drawPath(hook,Brush.linearGradient(listOf(Color(0xff778498),Color.White,Color(0xff9099a8),
                                Color.White,Color(0xff8a99b3)),Offset(88f,50f),Offset(175f,120f)),style=Stroke(15f,cap=StrokeCap.Round))
                            drawPath(hook,Color.White.copy(.55f),style=Stroke(2f))
                            val shape=RoundRect(62f,108f,198f,218f,CornerRadius(20f))
                            val shell=Path().apply {addRoundRect(shape)}
                            drawPath(shell,Brush.linearGradient(listOf(Color.White,Color(0xffc3cad3),Color(0xff9da6b3),
                                Color(0xff697382),Color(0xff8ecaff)),Offset(90f,108f),Offset(175f,222f)))
                            clipPath(shell) {
                                drawCircle(Brush.radialGradient(listOf(Color(0xff67bdff),Color.Transparent),
                                    Offset(191f,218f),65f),70f,Offset(191f,218f))
                                val x=5f+260*sweep
                                drawRect(Brush.linearGradient(listOf(Color.Transparent,Color.White.copy(.6f),Color.Transparent),
                                    Offset(x-35,138f),Offset(x+31,180f)))
                            }
                            drawPath(shell,Color.White.copy(.62f),style=Stroke(1.7f))
                            drawRoundRect(Color(0xff151820),Offset(123f,156f),Size(14f,30f),CornerRadius(6f))
                            drawCircle(Color(0xff151820),14f,Offset(130f,153f))
                        }
                    }
                }
                repeat(15) { i ->
                    val a=i*2.4f+turn*.65f
                    val r=75+((i*13)%36)+22*impact
                    val at=Offset(130+cos(a)*r,130+sin(a)*r)
                    val shine=(sin(p*11+i*7f)*.5f+.5f)
                    spark(at,(1.6f+5*shine)*(1+flash),(.16f+.68f*shine)*turn)
                }
                if(flash>0) drawCircle(Color.White.copy(.22f*flash),75+95*impact,Offset(130f,144f),style=Stroke(.9f))
            }
        }
    }
}

@Composable fun Intro(first:Boolean,enter:()->Unit,support:()->Unit) {
    val motion=remember {Animatable(if(ValueAnimator.areAnimatorsEnabled())0f else 1f)}
    LaunchedEffect(Unit){motion.animateTo(1f,tween(3700,easing=LinearEasing))}
    val p=motion.value
    val second=p>.48f
    val title=if(first)"Meet rock." else if(second)"Right where you left off." else "We heard you."
    val sub=if(first)"Pick the apps you want to keep private. Android verifies it’s you when you open them."
        else if(second)"Return to your screen after verification. Try separate lock profiles in Security."
        else "Switching apps shouldn’t lose your place."
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        val hero=(maxHeight*.40f).coerceIn(140.dp,325.dp)
        Canvas(Modifier.fillMaxSize()) {
            val centerPoint=Offset(size.width*.5f,size.height*.37f)
            repeat(6) { i ->
                val spread=p.section(.03f*i,.88f+i*.02f)
                val radius=size.minDimension*(.15f+.64f*spread)
                drawCircle(Color(0xff84bbff).copy((.13f*(1-spread)).coerceAtLeast(0f)),
                    radius,centerPoint,style=Stroke(1.5f))
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=26.dp,vertical=20.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceBetween) {
            Text("rock   /   ${BuildConfig.VERSION_NAME}",style=MaterialTheme.typography.labelMedium,color=Muted)
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                ChromeLock(p,Modifier.size(hero))
                AnimatedContent(title to sub,transitionSpec={
                    (fadeIn(tween(340))+slideInVertically(tween(430)){it/3}) togetherWith
                        (fadeOut(tween(190))+slideOutVertically(tween(230)){-it/3})
                },label="welcome") { (headline,copy) ->
                    Column(horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(headline,style=MaterialTheme.typography.headlineLarge,textAlign=TextAlign.Center,color=Color.White)
                        Spacer(Modifier.height(12.dp))
                        Text(copy,style=MaterialTheme.typography.bodyLarge,color=Color(0xffbbbfc8),textAlign=TextAlign.Center)
                    }
                }
            }
            Column(Modifier.widthIn(max=405.dp).padding(top=28.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Button(enter,Modifier.fillMaxWidth().heightIn(min=56.dp),colors=ButtonDefaults.buttonColors(Blue,Color.White)){
                    Text("Enter rock",fontWeight=FontWeight.Bold)
                }
                TextButton(support){Text("Love the update? Support rock",color=Color(0xff94caff))}
            }
        }
    }
}

@Composable fun LockBackdrop() {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize().blur(34.dp)) {
            val w=size.width
            val h=size.height
            for(i in 0..6) {
                val color=listOf(Blue,Color(0xffa366e9),Color(0xff29e9ac),Color(0xffff785c))[i%4]
                val y=h*(.18f+i*.09f)
                drawCircle(color.copy(.34f),w*.06f,Offset(w*.13f,y))
                drawRoundRect(Color.White.copy(.075f),Offset(.22f*w,y-.025f*h),Size(w*.48f,h*.04f),CornerRadius(20f))
                drawCircle(Blue.copy(.25f),w*.048f,Offset(w*.89f,y))
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(.32f),Color(0x99202225),Color.Black.copy(.85f)))))
    }
}

@Composable fun LoginScreen(ready:Boolean,busy:Boolean,secure:Boolean,message:String,unlock:()->Unit,settings:()->Unit) {
    Box(Modifier.fillMaxSize()) {
        LockBackdrop()
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(30.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            Image(painterResource(R.drawable.mark),null,Modifier.size(120.dp))
            Text(if(ready)"rock is locked" else "Welcome to rock",style=MaterialTheme.typography.headlineMedium,color=Color.White)
            Spacer(Modifier.height(10.dp))
            Text(message.ifEmpty { if(secure)"Verify with Android to continue" else "Set a screen lock before using rock" },
                color=Muted,textAlign=TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            if(!busy) Button(if(secure)unlock else settings,Modifier.heightIn(min=52.dp),
                colors=ButtonDefaults.buttonColors(Blue,Color.White)) {Text(if(secure)"Try again" else "Set up screen lock")}
        }
    }
}
