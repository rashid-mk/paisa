package dev.paisa
import android.content.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import kotlinx.coroutines.*

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.*
import kotlin.math.*

private data class Tool(val id:String,val title:String,val explanation:String,val icon:ImageVector,val keywords:String="")
private val groupsOfTools=listOf(
    "Plan your month" to listOf(
        Tool("Budgets","Spending limits","Set a monthly limit for a category.",Icons.Rounded.Savings,"budget food rent"),
        Tool("Schedules","Recurring payments","Check upcoming bills, income and instalments.",Icons.Rounded.EventRepeat,"repeat subscriptions EMI"),
        Tool("Templates","Saved entries","Reuse regular purchases without typing them again.",Icons.Rounded.Bookmarks,"bookmark templates"),
        Tool("Day notes","Daily notes","Leave a note on your calendar.",Icons.Rounded.EditNote,"memo")),
    "Organise your money" to listOf(
        Tool("Categories","Categories","Group expenses, reorder or hide categories.",Icons.Rounded.Category),
        Tool("Currencies","Exchange rates","Convert purchases in other currencies to rupees.",Icons.Rounded.CurrencyExchange,"foreign currency USD")),
    "Your data" to listOf(
        Tool("Import & backup","Backups & transfers","Back up, restore, import or export your history.",Icons.Rounded.CloudSync,"drive csv excel photo receipt"),
        Tool("PC Manager","Connect a computer","Edit your entries over the same Wi-Fi network.",Icons.Rounded.Devices,"pc desktop browser")),
    "Personalise" to listOf(
        Tool("Security","App lock","Choose how to unlock Paisa.",Icons.Rounded.Fingerprint,"security privacy password pin biometric fingerprint face"),
        Tool("Preferences","App preferences","Change colours, dates, widgets and reminders.",Icons.Rounded.Tune,"appearance theme dark light settings carry paise notification")),
    "Community" to listOf(
        Tool("Support","Support Paisa","Optional donations, feedback and source code.",Icons.Rounded.FavoriteBorder,"donate donation tip help github contribute privacy")))
private val toolsById=groupsOfTools.flatMap{it.second}.associateBy{it.id}
fun toolTitle(id:String)=toolsById[id]?.title?:id
fun toolDetail(id:String)=toolsById[id]?.explanation?:""

@Composable fun Seal(icon:ImageVector,size:Int){
    val tint=actionFill
    Box(Modifier.size(size.dp),contentAlignment=Alignment.Center){
        Canvas(Modifier.fillMaxSize()){
            val path=androidx.compose.ui.graphics.Path()
            for(i in 0..180){
                val theta=2*PI*i/180
                val r=this.size.minDimension*(.464+.034*cos(10*theta))
                val x=center.x+(r*cos(theta)).toFloat()
                val y=center.y+(r*sin(theta)).toFloat()
                if(i==0)path.moveTo(x,y) else path.lineTo(x,y)
            }
            path.close()
            drawPath(path,tint)
        }
        Icon(icon,null,Modifier.size((size*.5f).dp),tint=actionText)
    }
}
fun groupShape(i:Int,count:Int):RoundedCornerShape{
    val top=if(i==0)26.dp else 6.dp
    val bottom=if(i==count-1)26.dp else 6.dp
    return RoundedCornerShape(top,top,bottom,bottom)
}
@Composable fun SettingLink(icon:ImageVector,title:String,summary:String,i:Int,count:Int,click:()->Unit,checked:Boolean?=null){
    Surface(onClick=click,shape=groupShape(i,count),color=scheme.surface,modifier=Modifier.fillMaxWidth()){
        Row(Modifier.padding(horizontal=16.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
            val tone=when(i%4){0->Tone.Sky;1->Tone.Rose;2->Tone.Lime;else->Tone.Sun}
            Box(Modifier.size(42.dp).background(tone.fill,RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){
                Icon(icon,null,Modifier.size(22.dp),tint=tone.text)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(title,style=MaterialTheme.typography.titleMedium)
                Hint(summary)
            }
            if(checked!=null)Switch(checked,null)
            else Icon(Icons.Rounded.ChevronRight,null,Modifier.size(20.dp),tint=scheme.onSurfaceVariant)
        }
    }
}
@Composable private fun Shortcut(icon:ImageVector,label:String,state:String,modifier:Modifier,color:Color,foreground:Color,click:()->Unit){
    Surface(onClick=click,modifier=modifier,shape=RoundedCornerShape(26.dp),color=color,contentColor=foreground){
        Column(Modifier.padding(16.dp)){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Box(Modifier.size(42.dp).background(foreground.copy(alpha=.09f), CircleShape),contentAlignment=Alignment.Center){
                    Icon(icon,null,Modifier.size(25.dp))
                }
                Icon(Icons.Rounded.ArrowOutward,null,Modifier.size(18.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(label,style=MaterialTheme.typography.titleMedium)
            Text(state,style=MaterialTheme.typography.bodySmall)
        }
    }
}
@Composable fun More(b:Book,select:(String)->Unit){
    val a=app
    var q by remember{mutableStateOf("")}
    val list=rememberLazyListState()
    val sections=remember(q){groupsOfTools.map{(name,tools)->name to tools.filter{
        "${it.title} ${it.id} ${it.explanation} ${it.keywords}".contains(q.trim(),true)
    }}.filter{it.second.isNotEmpty()}}
    LaunchedEffect(q){list.scrollToItem(0)}
    Column(Modifier.fillMaxSize()){
        Row(Modifier.fillMaxWidth().padding(top=16.dp,bottom=14.dp),verticalAlignment=Alignment.CenterVertically){
            Text("More",Modifier.weight(1f),style=MaterialTheme.typography.headlineMedium)
            PaisaMark(46)
        }
        Surface(shape=CircleShape,color=scheme.surface){
            Row(Modifier.fillMaxWidth().heightIn(min=54.dp).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Rounded.Search,null,tint=scheme.onSurfaceVariant)
                BasicTextField(q,{q=it},modifier=Modifier.weight(1f).padding(horizontal=12.dp).semantics{contentDescription="Search settings"},
                    textStyle=MaterialTheme.typography.bodyLarge.copy(color=scheme.onSurface),cursorBrush=SolidColor(scheme.primary),singleLine=true,
                    decorationBox={field->if(q.isEmpty())Text("Find a setting or tool",color=scheme.onSurfaceVariant);field()})
                if(q!="")Action(Icons.Rounded.Close,"Clear search"){q=""}
            }
        }
        LazyColumn(state=list,contentPadding=PaddingValues(top=14.dp,bottom=40.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            if(q.isBlank())item{
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Shortcut(Icons.Rounded.Fingerprint,"App lock",if(a.secure())"On" else "Off · Set up",Modifier.weight(1f),Tone.Rose.fill,Tone.Rose.text){select("Security")}
                    Shortcut(Icons.Rounded.Backup,"Backups",if(a.prefs.contains("dest"))"Daily" else "Save a copy",Modifier.weight(1f),scheme.primaryContainer,scheme.onPrimaryContainer){select("Import & backup")}
                }
            }
            if(sections.isEmpty())item{Panel{Text("No matching settings");Hint("Try “PIN”, “budget” or “export”.")}}
            sections.forEach{(name,tools)->
                item{SectionLabel(name)}
                itemsIndexed(tools,key={_,t->t.id}){i,t->
                    val summary=when(t.id){
                        "Templates"->if(b.s.templates.isEmpty())t.explanation else "${b.s.templates.size} saved · Tap to reuse"
                        "Schedules"->if(b.s.rules.isEmpty())t.explanation else "Next payment · "+b.s.rules.minOf{it.date(it.next)}
                        else->t.explanation
                    }
                    SettingLink(t.icon,t.title,summary,i,tools.size,{select(t.id)})
                }
            }
        }
    }
}
