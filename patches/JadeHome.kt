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
import androidx.compose.ui.platform.LocalContext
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

private val JadeBg = Color(0xFF062C26)
private val JadeDeep = Color(0xFF103D34)
private val JadeCore = Color(0xFF1B6955)
private val JadeFlow = Color(0xFF55A98A)
private val JadeLight = Color(0xFF9AD9BD)
private val JadeGold = Color(0xFFD8C28D)

@Composable
internal fun JadeHomeScreen(onOpenTone: () -> Unit, onOpenLab: () -> Unit, onOpenMine: () -> Unit) {
    val context = LocalContext.current
    var liquid by rememberSaveable {
        mutableStateOf(context.getSharedPreferences("appearance", 0).getBoolean("liquid_jade", true))
    }
    LaunchedEffect(liquid) {
        context.getSharedPreferences("appearance", 0).edit().putBoolean("liquid_jade", liquid).apply()
    }
    var selectedTone by rememberSaveable { mutableIntStateOf(0) }
    val names = listOf("宫", "商", "角", "徵", "羽")
    val bg = if (liquid) JadeBg else Color(0xFF183D34)
    val panelTop = if (liquid) Color(0xFF1B6955) else Color(0xFF356B58)
    val panelBottom = if (liquid) Color(0xFF0A3029) else Color(0xFF173B32)
    val textGold = if (liquid) JadeGold else Color(0xFFE0D0A6)
    val jadeLight = if (liquid) JadeLight else Color(0xFFB7CDB8)
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(if (liquid)
                listOf(JadeBg, Color(0xFF0C4035), JadeBg)
            else listOf(Color(0xFF244D40), Color(0xFF183D34), Color(0xFF102F29))))
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("𝄞", color = textGold, fontSize = 39.sp, modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text("中华音律", color = textGold, fontSize = 25.sp, fontWeight = FontWeight.Medium)
                Text("五音 · 十二律", color = jadeLight, fontSize = 12.sp, letterSpacing = 3.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(if (liquid) "◈" else "◇", color = textGold, fontSize = 25.sp,
                    modifier = Modifier.clip(CircleShape).clickable { liquid = !liquid }.padding(horizontal = 10.dp, vertical = 3.dp))
                Text(if (liquid) "玉液流光" else "温玉凝章", color = jadeLight, fontSize = 9.sp)
            }
        }

        // The pentatonic jade torus keeps the reference composition in both themes.
        BoxWithConstraints(Modifier.fillMaxWidth().height(292.dp), contentAlignment = Alignment.Center) {
            val centerX = maxWidth / 2
            val radius = minOf(maxWidth * .355f, 112.dp)
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * .335f
                if (liquid) {
                    // Liquid jade: layered translucent gradients, inner light and fluid highlights.
                    drawCircle(Color.Black.copy(alpha=.48f), r+22.dp.toPx(), Offset(c.x,c.y+8.dp.toPx()), style=Stroke(31.dp.toPx()))
                    drawCircle(Brush.sweepGradient(listOf(JadeDeep,JadeFlow,JadeCore,Color(0xFF83CDAA),JadeDeep,JadeCore),c), r+7.dp.toPx(), c, style=Stroke(31.dp.toPx()))
                    drawCircle(Brush.sweepGradient(listOf(JadeLight.copy(alpha=.82f),Color.Transparent,JadeLight.copy(alpha=.48f),Color.Transparent,JadeFlow),c), r+7.dp.toPx(), c, style=Stroke(3.dp.toPx()))
                    drawCircle(Brush.sweepGradient(listOf(Color(0xFF06251F),JadeFlow,JadeDeep,Color(0xFF8BD0AD),JadeDeep),c), r-9.dp.toPx(), c, style=Stroke(9.dp.toPx()))
                    drawArc(Brush.sweepGradient(listOf(Color.Transparent,JadeLight.copy(alpha=.48f),Color.Transparent,JadeGold.copy(alpha=.16f),Color.Transparent),c),
                        205f, 104f, false, c, style=Stroke(5.dp.toPx()))
                    drawArc(Brush.sweepGradient(listOf(Color.Transparent,JadeLight.copy(alpha=.34f),Color.Transparent),c),
                        22f, 74f, false, c, style=Stroke(3.dp.toPx()))
                } else {
                    // Solid jade: calmer carved-stone body, a stable bevel and restrained inset groove.
                    drawCircle(Color.Black.copy(alpha=.38f), r+23.dp.toPx(), Offset(c.x,c.y+10.dp.toPx()), style=Stroke(34.dp.toPx()))
                    drawCircle(Brush.linearGradient(listOf(Color(0xFF6D9278),Color(0xFF285746),Color(0xFF78957A),Color(0xFF244B3D))), r+7.dp.toPx(), c, style=Stroke(34.dp.toPx()))
                    drawCircle(Color(0xFFB9C9A6).copy(alpha=.34f), r+7.dp.toPx(), c, style=Stroke(1.6.dp.toPx()))
                    drawCircle(Brush.linearGradient(listOf(Color(0xFF17382F),Color(0xFF496D55),Color(0xFF1C4034))), r-10.dp.toPx(), c, style=Stroke(8.dp.toPx()))
                    drawCircle(Color(0xFF9BAF8C).copy(alpha=.10f), r-25.dp.toPx(), c)
                }
                // A restrained gold sound glyph sits at the center in both materials.
                val bars = listOf(8,15,24,36,49,32,20,42,58,35,18,29,44,24,12)
                val gap=5.dp.toPx(); val bw=2.2.dp.toPx(); val total=bars.size*(bw+gap)
                bars.forEachIndexed { i,h ->
                    val x=c.x-total/2f+i*(bw+gap)
                    drawLine(JadeGold.copy(alpha=if(liquid) .96f else .88f),Offset(x,c.y-h.dp.toPx()/2),Offset(x,c.y+h.dp.toPx()/2),bw)
                }
            }
            names.forEachIndexed { i, name ->
                val angle = -PI/2 + i*2*PI/5
                val x = centerX + radius*cos(angle).toFloat()
                val y = 146.dp + radius*sin(angle).toFloat()
                val nodeBrush = if (liquid)
                    Brush.radialGradient(listOf(Color(0xFF3A8D70),JadeDeep,Color(0xFF05251F)))
                else Brush.linearGradient(listOf(Color(0xFF6F9278),Color(0xFF315D49),Color(0xFF1B4034)))
                Box(Modifier.offset(x=x-25.dp,y=y-25.dp).size(50.dp).clip(CircleShape)
                    .background(nodeBrush)
                    .border(if(liquid) 1.5.dp else 1.dp,
                        Brush.linearGradient(listOf(jadeLight,textGold.copy(alpha=.55f),JadeCore)),CircleShape)
                    .clickable { selectedTone=i }, contentAlignment=Alignment.Center) {
                    Text(name,color=if(selectedTone==i) Color.White else textGold,fontSize=24.sp,fontWeight=FontWeight.SemiBold)
                }
            }
        }

        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(panelTop,panelBottom,if(liquid) Color(0xFF164E40) else Color(0xFF284D3D))))
            .border(1.dp,jadeLight.copy(alpha=if(liquid) .38f else .25f),RoundedCornerShape(22.dp))
            .clickable(onClick=onOpenTone).padding(horizontal=14.dp,vertical=10.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Text("♆",color=textGold,fontSize=27.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("黄钟基准",color=jadeLight,fontSize=12.sp)
                Text("256.00 Hz",color=textGold,fontSize=21.sp,fontWeight=FontWeight.Medium)
            }
            Box(Modifier.width(1.dp).height(42.dp).background(jadeLight.copy(alpha=.3f)))
            Spacer(Modifier.width(12.dp))
            Column { Text("三分损益",color=Color(0xFFE9E2CC),fontSize=14.sp); Text("当前律制  ⌄",color=jadeLight,fontSize=11.sp) }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            JadeShortcut("♧","五音十二律","探索宫商角徵羽",onOpenTone,Modifier.weight(1f),liquid)
            JadeShortcut("▥","实时音频","观测频率与声音",onOpenLab,Modifier.weight(1f),liquid)
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            JadeShortcut("♟","编钟实验室","体验传统乐器",onOpenLab,Modifier.weight(1f),liquid)
            JadeShortcut("⬡","激活中心","管理授权与连接",onOpenMine,Modifier.weight(1f),liquid)
        }
        Text(if(liquid) "一曲清音，如玉流转，沁入心脾。" else "温润如玉，清雅有度。",
            color=textGold.copy(alpha=.9f),fontSize=12.sp,letterSpacing=1.2.sp)
    }
}

@Composable
private fun JadeShortcut(icon:String,title:String,subtitle:String,onClick:()->Unit,modifier:Modifier=Modifier,liquid:Boolean) {
    val top = if(liquid) Color(0xFF1B6A55) else Color(0xFF53765D)
    val bottom = if(liquid) Color(0xFF0A3A30) else Color(0xFF1D4235)
    val edge = if(liquid) JadeLight.copy(alpha=.3f) else Color(0xFFB9C9A6).copy(alpha=.22f)
    Row(modifier.height(66.dp).clip(RoundedCornerShape(19.dp))
        .background(Brush.linearGradient(listOf(top,bottom,if(liquid) Color(0xFF164C3F) else Color(0xFF345541))))
        .border(1.dp,edge,RoundedCornerShape(19.dp))
        .clickable(onClick=onClick).padding(horizontal=9.dp,vertical=8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        Text(icon,color=JadeGold,fontSize=24.sp)
        Column(Modifier.weight(1f)) {
            Text(title,color=JadeGold,fontSize=13.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
            Text(subtitle,color=if(liquid) JadeLight else Color(0xFFC5D0B8),fontSize=9.sp,maxLines=1)
        }
    }
}
