package dev.paisa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.*

// The same colour pair is used for a card, its label and its matching icon.
enum class Tone(val paper:Color, val ink:Color, val night:Color, val glow:Color) {
    Lime(Color(0xffd4f492), Color(0xff1e3411), Color(0xff203318), Color(0xffd5fa9c)),
    Sky(Color(0xffbedcff), Color(0xff163864), Color(0xff142b46), Color(0xffb7daff)),
    Rose(Color(0xffffe0ef), Color(0xff842952), Color(0xff3b1a2c), Color(0xffffbfdb)),
    Mint(Color(0xffbff1e1), Color(0xff114f43), Color(0xff10362e), Color(0xffaff1dc)),
    Sun(Color(0xffffe7ac), Color(0xff63430c), Color(0xff35280f), Color(0xffffdf96))
}
val nightMode @Composable get() = scheme.background == Color.Black
val Tone.fill @Composable get() = if(nightMode) night else paper
val Tone.text @Composable get() = if(nightMode) glow else ink
val actionFill @Composable get() = scheme.primary
val actionText @Composable get() = scheme.onPrimary

@Composable
fun TintCard(tone:Tone, modifier:Modifier=Modifier, body:@Composable ColumnScope.()->Unit) {
    val base=tone.fill
    val wash=if(nightMode) Color.White.copy(alpha=.05f) else Color.White.copy(alpha=.35f)
    Surface(modifier=modifier, shape=round, color=base, contentColor=tone.text) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(wash,Color.Transparent)))
            .padding(horizontal=16.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(6.dp),content=body)
    }
}

@Composable
fun OrbitBackground(modifier:Modifier) {
    val tint=scheme.onPrimaryContainer.copy(alpha=.09f)
    Canvas(modifier) {
        val center=Offset(size.width-24.dp.toPx(), size.height*.85f)
        for (r in 1..5) drawCircle(tint, (r*17).dp.toPx(), center, style=Stroke(6.dp.toPx()))
    }
}

@Composable
fun TabDock(tab:Int, select:(Int)->Unit, add:()->Unit) {
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=10.dp,vertical=10.dp),
        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        Surface(shape=CircleShape,shadowElevation=6.dp,
            color=if(nightMode)Color(0xff191a1d) else Color(0xffeef0f5),
            modifier=Modifier.weight(1f,fill=false).widthIn(max=268.dp)) {
            Row(Modifier.selectableGroup().padding(6.dp),horizontalArrangement=Arrangement.SpaceEvenly) {
                tabs.forEachIndexed { i,label ->
                    val active=tab==i
                    Box(Modifier.weight(1f).height(48.dp).clip(CircleShape)
                        .selectable(active,role=Role.Tab,onClick={select(i)}),contentAlignment=Alignment.Center) {
                        Box(Modifier.size(48.dp).background(if(active)scheme.surfaceBright else Color.Transparent,CircleShape),
                            contentAlignment=Alignment.Center) {
                            Icon(icons[i],label,Modifier.size(24.dp),tint=if(active)actionFill else scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        FloatingActionButton(onClick=add,shape=CircleShape,containerColor=actionFill,contentColor=actionText,
            modifier=Modifier.size(58.dp)) {
            Icon(Icons.Rounded.Add,if(tab==2)"Add account" else "Add transaction",Modifier.size(30.dp))
        }
    }
}

@Composable
fun PaisaMark(size:Int) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(30))
        .background(androidx.compose.ui.res.colorResource(R.color.launcher_lime))){
        Image(androidx.compose.ui.res.painterResource(R.drawable.wallet_front),null,
            Modifier.fillMaxSize().graphicsLayer { scaleX=1.5f; scaleY=1.5f })
    }
}
