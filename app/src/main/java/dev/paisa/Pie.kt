package dev.paisa

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.*

val palette=listOf(Color(0xfffa7168),Color(0xffff9950),Color(0xffffcc50),Color(0xffa9d955),
    Color(0xff46c7a4),Color(0xff52aff0),Color(0xff9983ef),Color(0xffee80bc))

internal data class Sector(val slice:Slice,val start:Float,val end:Float) {
    val angle=if(end-start==360f)0.0 else Math.toRadians((start+end)/2.0-90)
    val right=cos(angle)>=0
    val color get()=palette[slice.colorIndex%palette.size]
    val share get()=if(end-start<0.18f)"<0.1%" else "%.1f%%".format((end-start)/3.6)
    fun opacity(progress:Float)=((progress-start/480f-.08f)/.17f).coerceIn(0f,1f)
}

internal fun sectors(values:List<Slice>):List<Sector>{
    val total=values.sumOf{it.amount}
    if(total<=0)return emptyList()
    var sum=0L
    return values.map{
        val start=sum*360.0/total
        sum+=it.amount
        Sector(it,start.toFloat(),(sum*360.0/total).toFloat())
    }
}

// Coordinates in dp, relative to the centre. Keep the largest labels on each side.
internal fun labelOffsets(parts:List<Sector>,radius:Float,gap:Float,limit:Int):Map<Sector,Float> =
    parts.groupBy{it.right}.values.flatMap{side->
        val ordered=side.take(limit).sortedBy{sin(it.angle)}
        var previous=Float.NEGATIVE_INFINITY
        val bound=max(radius+8f,(ordered.size-1)*gap/2f)
        ordered.mapIndexed{i,part->
            val desired=sin(part.angle).toFloat()*(radius+12f)
            val last=bound-(ordered.lastIndex-i)*gap
            previous=max(previous+gap,desired).coerceAtMost(last)
            part to previous
        }
    }.toMap()

@Composable
fun Pie(values:List<Slice>,categories:List<Category>,reveal:State<Float>,select:(String)->Unit){
    val parts=remember(values){sectors(values)}
    if(parts.isEmpty()){Hint("No positive totals for this period");return}
    val total=remember(values){values.sumOf{it.amount}}
    val names=remember(values,categories){
        values.associate{v->
            val icon=categories.find{it.name==v.name}?.icon.orEmpty()
            v.name to if(icon.isBlank()||icon=="•"||v.name.startsWith(icon))v.name else "$icon ${v.name}"
        }
    }
    Text(money(total,false),Modifier.fillMaxWidth(),textAlign=androidx.compose.ui.text.style.TextAlign.Center,style=MaterialTheme.typography.headlineSmall)
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        val scale=LocalDensity.current.fontScale
        val labels=maxWidth>=270.dp && scale<=1.35f
        val radius=minOf(106.dp,maxWidth*(if(labels).215f else .32f))
        val gap=maxOf(48.dp,44.dp*scale)
        val offsets=remember(parts,radius,gap,labels){
            if(labels)labelOffsets(parts,radius.value,gap.value,4) else emptyMap()
        }
        val half=maxOf(radius+10.dp,(offsets.values.maxOfOrNull{abs(it)}?:0f).dp+gap/2)
        val labelWidth=maxWidth/2-radius-13.dp
        val rightLabelX=maxWidth-labelWidth
        val separator=scheme.surface
        Box(Modifier.fillMaxWidth().height(half*2)){
            Canvas(Modifier.fillMaxSize().pointerInput(parts,radius,reveal){
                detectTapGestures{p->
                    val x=p.x-size.width/2f
                    val y=p.y-size.height/2f
                    if(hypot(x,y)>radius.toPx())return@detectTapGestures
                    val angle=(atan2(y,x)*180/PI+450)%360
                    if(angle<360*reveal.value)parts.firstOrNull{angle<it.end}?.let{select(it.slice.name)}
                }
            }){
                val r=radius.toPx()
                val progress=reveal.value
                val edge=min(360f,progress*420f)
                val origin=center-Offset(r,r)
                val bounds=Size(r*2,r*2)
                for(part in parts){
                    val sweep=min(edge,part.end)-part.start
                    if(sweep<=0f)break
                    drawArc(part.color,part.start-90f,sweep,true,origin,bounds)
                }
                if(parts.size>1)for(part in parts){
                    if(part.start>=edge)break
                    val a=Math.toRadians(part.start.toDouble()-90)
                    val vector=Offset(cos(a).toFloat(),sin(a).toFloat())
                    drawLine(separator,center,center+vector*r,min(1.4.dp.toPx(),r*(part.end-part.start)*.006f))
                }
                for((part,y) in offsets){
                    val direction=if(part.right)1f else -1f
                    val ray=Offset(cos(part.angle).toFloat(),sin(part.angle).toFloat())
                    val start=center+ray*(r+1.dp.toPx())
                    val bend=start+ray*10.dp.toPx()
                    val end=center+Offset(direction*(r+9.dp.toPx()),y.dp.toPx())
                    val path=Path().apply{
                        moveTo(start.x,start.y)
                        cubicTo(bend.x,bend.y,end.x-direction*8.dp.toPx(),end.y,end.x,end.y)
                    }
                    drawPath(path,part.color,alpha=part.opacity(progress),style=Stroke(1.4.dp.toPx(),cap=StrokeCap.Round))
                }
            }
            offsets.forEach{(part,y)->
                val name=part.slice.name
                Column(Modifier.absoluteOffset(if(part.right)rightLabelX else 0.dp,half+y.dp-gap/2)
                    .size(labelWidth,gap).graphicsLayer{
                        alpha=part.opacity(reveal.value)
                        translationY=(1-alpha)*5.dp.toPx()
                    }.clickable(role=Role.Button){select(name)},
                    horizontalAlignment=if(part.right)Alignment.Start else Alignment.End,
                    verticalArrangement=Arrangement.Center){
                    Text(names.getValue(name),fontWeight=FontWeight.Bold,fontSize=12.sp,lineHeight=16.sp,
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(part.share,color=scheme.onSurfaceVariant,fontSize=12.sp,lineHeight=16.sp)
                }
            }
        }
    }
    parts.forEach{part->
        val v=part.slice
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clip(RoundedCornerShape(12.dp))
            .clickable(role=Role.Button){select(v.name)}.padding(horizontal=4.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.size(10.dp).background(part.color,CircleShape))
            Text(v.name,Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium)
            Hint(part.share)
            Text(money(v.amount),fontWeight=FontWeight.Medium)
        }
    }
}
