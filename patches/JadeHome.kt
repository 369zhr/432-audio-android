package com.example.audi432

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val JBg = Color(0xFF062C26)
private val JDeep = Color(0xFF103D34)
private val JCore = Color(0xFF1B6955)
private val JFlow = Color(0xFF55A98A)
private val JLight = Color(0xFF9AD9BD)
private val JGold = Color(0xFFD8C28D)

@Composable
internal fun JadeHomeScreen(onOpenTone: () -> Unit, onOpenLab: () -> Unit, onOpenMine: () -> Unit) {
    var liquid by rememberSaveable { mutableStateOf(true) }
    var selectedTone by rememberSaveable { mutableIntStateOf(0) }
    val names = listOf("宫", "商", "角", "徵", "羽")
    val bg = if (liquid) JBg else Color(0xFF123B32)
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bg, Color(0xFF0C4035), bg)))
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("𝄞", color = JGold, fontSize = 39.sp, modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text("中华音律", color = JGold, fontSize = 25.sp, fontWeight = FontWeight.Medium)
                Text("五音 · 十二律", color = JLight, fontSize = 12.sp, letterSpacing = 3.sp)
            }
            Text(if (liquid) "◈" else "◇", color = JGold, fontSize = 25.sp,
                modifier = Modifier.clip(CircleShape).clickable { liquid = !liquid }.padding(9.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(292.dp), contentAlignment = Alignment.Center) {
            val centerX = maxWidth / 2
            val radius = minOf(maxWidth * .355f, 112.dp)
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * .335f
                drawCircle(Color.Black.copy(alpha=.45f), r+22.dp.toPx(), Offset(c.x,c.y+8.dp.toPx()), style=Stroke(31.dp.toPx()))
                drawCircle(Brush.sweepGradient(listOf(JDeep,JFlow,JCore,Color(0xFF83CDAA),JDeep,JCore),c), r+7.dp.toPx(), c, style=Stroke(31.dp.toPx()))
                drawCircle(Brush.sweepGradient(listOf(JLight.copy(alpha=.8f),Color.Transparent,JLight.copy(alpha=.45f),Color.Transparent,JFlow),c), r+7.dp.toPx(), c, style=Stroke(3.dp.toPx()))
                drawCircle(Brush.sweepGradient(listOf(Color(0xFF06251F),JFlow,JDeep,Color(0xFF8BD0AD),JDeep),c), r-9.dp.toPx(), c, style=Stroke(9.dp.toPx()))
                drawCircle(JLight.copy(alpha=.10f), r-25.dp.toPx(), c)
                val bars = listOf(8,15,24,36,49,32,20,42,58,35,18,29,44,24,12)
                val gap=5.dp.toPx(); val bw=2.2.dp.toPx(); val total=bars.size*(bw+gap)
                bars.forEachIndexed { i,h ->
                    val x=c.x-total/2f+i*(bw+gap)
                    drawLine(JGold,Offset(x,c.y-h.dp.toPx()/2),Offset(x,c.y+h.dp.toPx()/2),bw)
                }
            }
            names.forEachIndexed { i, name ->
                val angle = -PI/2 + i*2*PI/5
                val x = centerX + radius*cos(angle).toFloat()
                val y = 146.dp + radius*sin(angle).toFloat()
                Box(Modifier.offset(x=x-25.dp,y=y-25.dp).size(50.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF3A8D70),JDeep,Color(0xFF05251F))))
                    .border(1.5.dp,Brush.linearGradient(listOf(JLight,JGold.copy(alpha=.55f),JCore)),CircleShape)
                    .clickable { selectedTone=i }, contentAlignment=Alignment.Center) {
                    Text(name,color=if(selectedTone==i) Color.White else JGold,fontSize=24.sp,fontWeight=FontWeight.SemiBold)
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(JCore,JDeep,Color(0xFF164E40))))
            .border(1.dp,JLight.copy(alpha=.38f),RoundedCornerShape(22.dp))
            .clickable(onClick=onOpenTone).padding(horizontal=14.dp,vertical=10.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Text("♆",color=JGold,fontSize=27.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("黄钟基准",color=JLight,fontSize=12.sp)
                Text("256.00 Hz",color=JGold,fontSize=21.sp,fontWeight=FontWeight.Medium)
            }
            Box(Modifier.width(1.dp).height(42.dp).background(JLight.copy(alpha=.3f)))
            Spacer(Modifier.width(12.dp))
            Column { Text("三分损益",color=Color(0xFFE9E2CC),fontSize=14.sp); Text("当前律制  ⌄",color=JLight,fontSize=11.sp) }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            JadeShortcut("♧","五音十二律","探索宫商角徵羽",onOpenTone,Modifier.weight(1f))
            JadeShortcut("▥","实时音频","观测频率与声音",onOpenLab,Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            JadeShortcut("♟","编钟实验室","体验传统乐器",onOpenLab,Modifier.weight(1f))
            JadeShortcut("⬡","激活中心","管理授权与连接",onOpenMine,Modifier.weight(1f))
        }
        Text("一曲清音，如玉流转，沁入心脾。",color=JGold.copy(alpha=.9f),fontSize=12.sp,letterSpacing=1.2.sp)
    }
}

@Composable
private fun JadeShortcut(icon:String,title:String,subtitle:String,onClick:()->Unit,modifier:Modifier=Modifier) {
    Row(modifier.height(66.dp).clip(RoundedCornerShape(19.dp))
        .background(Brush.linearGradient(listOf(JCore,JDeep,Color(0xFF164C3F))))
        .border(1.dp,JLight.copy(alpha=.3f),RoundedCornerShape(19.dp))
        .clickable(onClick=onClick).padding(horizontal=9.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        Text(icon,color=JGold,fontSize=24.sp)
        Column(Modifier.weight(1f)) {
            Text(title,color=JGold,fontSize=13.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
            Text(subtitle,color=JLight,fontSize=9.sp,maxLines=1)
        }
    }
}
