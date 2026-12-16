package dev.paisa
import android.content.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.*
import java.time.temporal.TemporalAdjusters

@Composable fun Summary(labels:List<String>,values:List<Long>,decimals:Boolean=true){
    Surface(color=ink,shape=round){
        Column(Modifier.fillMaxWidth().padding(20.dp)){
            Text(labels[2],color=Color.White.copy(alpha=.8f),fontSize=13.sp)
            Text(money(values[2],decimals),fontSize=30.sp,fontWeight=FontWeight.SemiBold,color=Color.White)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                repeat(2){i->Column(Modifier.weight(1f)){
                    Text(labels[i],fontSize=12.sp,color=Color.White.copy(alpha=.8f))
                    Text(money(values[i],decimals),fontWeight=FontWeight.SemiBold,color=if(i==0)lime else Color(0xffffbdb6))
                }}
            }
        }
    }
}
@Composable fun Entry(t:Tx,s:Settings,selected:Boolean,click:()->Unit,long:()->Unit=click){
    val cat=s.cats.find{it.name==t.category}
    val plus=t.type=="Income"||t.type=="Refund"
    Surface(color=if(selected)scheme.primaryContainer else scheme.surface,shape=RoundedCornerShape(16.dp),modifier=Modifier.padding(vertical=3.dp).combinedClickable(onClick=click,onLongClick=long)){
        Row(Modifier.fillMaxWidth().padding(13.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(40.dp).background(scheme.surfaceVariant.copy(alpha=.5f),CircleShape),contentAlignment=Alignment.Center){
                Text(when{selected->"✓";t.type=="Transfer"->"⇄";else->cat?.icon?:"•"},fontSize=19.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)){
                Text(t.note.ifBlank{if(t.type=="Transfer")"To "+t.to else t.category.ifBlank{t.type}},maxLines=1,fontWeight=FontWeight.SemiBold)
                Hint(t.account+" · "+if(t.type=="Transfer")t.to else t.category+" "+t.tags)
            }
            Column(horizontalAlignment=Alignment.End){
                Text((if(plus)"+" else if(t.type=="Expense")"−" else "")+money(t.amount,s.decimals),fontWeight=FontWeight.SemiBold,color=if(plus)scheme.primary else scheme.onSurface)
                if(t.fee>0)Hint("Fee "+money(t.fee))
                else if(t.currency!="INR")Hint(t.currency+" "+t.original)
            }
        }
    }
}
val palette=listOf(Color(0xff167565),Color(0xffeb9965),Color(0xff8c7cc8),Color(0xffe1b647),Color(0xff6aaec7),rose)
@Composable fun Pie(parts:Map<String,Long>,select:(String)->Unit){
    val values=parts.filterValues{it>0}.entries.sortedByDescending{it.value}
    val total=values.sumOf{it.value}
    if(total<=0){Hint("No positive totals for this period");return}
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        Canvas(Modifier.size(190.dp).padding(16.dp).pointerInput(values){
            detectTapGestures{p->
                val angle=(atan2(p.y-size.height/2,p.x-size.width/2)*180/PI+450)%360
                var end=0.0
                values.firstOrNull{end+=it.value*360.0/total;angle<end}?.let{select(it.key)}
            }
        }){
            var start=-90f
            values.forEachIndexed{i,v->
                val arc=v.value*360f/total
                drawArc(palette[i%palette.size],start,max(.1f,arc-1),false,style=Stroke(25.dp.toPx()))
                start+=arc
            }
        }
        Text(money(total,false),fontWeight=FontWeight.Bold)
    }
    values.forEachIndexed{i,v->
        Row(Modifier.fillMaxWidth().clickable{select(v.key)}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(10.dp).background(palette[i%palette.size],CircleShape))
            Text(v.key,Modifier.weight(1f).padding(start=10.dp))
            Hint("${(v.value*100.0/total).roundToInt()}%    ")
            Text(money(v.value))
        }
    }
}
@Composable fun Trend(points:List<Pair<String,Long>>,select:(Int)->Unit={}){
    val max=points.maxOfOrNull{abs(it.second)}?.coerceAtLeast(1)?:1
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Bottom){
        points.forEachIndexed{i,(label,n)->
            Column(Modifier.weight(1f).clickable{select(i)},horizontalAlignment=Alignment.CenterHorizontally){
                Text((n/100).toString(),fontSize=10.sp,maxLines=1)
                Box(Modifier.width(22.dp).height((4+64*abs(n.toFloat()/max)).dp).background(if(n<0)rose else scheme.primary,RoundedCornerShape(6.dp)))
                Hint(label)
            }
        }
    }
}
@Composable fun Budgets(s:Settings,month:YearMonth,list:List<Tx>){
    val keys=s.budgets.keys.map{it.substringAfter('|')}.distinct()
    if(keys.isEmpty())Hint("Set monthly limits in More → Budgets.")
    keys.forEach{k->
        val limit=s.budgets["$month|$k"]?:s.budgets[k]?:return@forEach
        val spent=list.filter{it.category==k||it.category.startsWith("$k › ")}.sumOf{it.spent()}
        Text(k+" · "+money(limit-spent)+" left")
        LinearProgressIndicator(progress={(spent.toFloat()/limit).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=if(spent>limit)rose else scheme.primary)
        Hint(money(spent)+" of "+money(limit))
    }
}
@Composable fun Journal(b:Book,stats:Boolean,edit:(Tx)->Unit){
    val a=app
    val s=b.s
    var m by remember{mutableStateOf(period(LocalDate.now(),s.month))}
    var mode by remember(stats){mutableStateOf(if(stats)"Month" else s.start)}
    var q by remember{mutableStateOf("")}
    var filter by remember{mutableStateOf(false)}
    var acc by remember{mutableStateOf("All accounts")}
    var cat by remember{mutableStateOf("All categories")}
    var kind by remember{mutableStateOf("All types")}
    var chart by remember{mutableStateOf("Spending")}
    var start by remember{mutableStateOf(today())}
    var end by remember{mutableStateOf(today())}
    var day by remember(m,mode){mutableStateOf("")}
    var selection by remember{mutableStateOf(setOf<String>())}
    var confirm by remember{mutableStateOf(false)}
    val first=m.atDay(s.month)
    val from=when(mode){"Year","Monthly"->m.withMonth(1).atDay(s.month);"Custom"->LocalDate.parse(start);"Week"->LocalDate.parse(start).with(TemporalAdjusters.previousOrSame(DayOfWeek.of(s.week)));else->first}
    val until=when(mode){"Year","Monthly"->from.plusYears(1);"Custom"->LocalDate.parse(end).plusDays(1);"Week"->from.plusWeeks(1);else->first.plusMonths(1)}
    val all=remember(b){b.rows.sortedWith(compareByDescending<Tx>{it.date}.thenByDescending{it.time})}
    val list=remember(all,from,until,acc,kind,cat,q,day){
        val lo=from.toString();val hi=until.toString()
        all.filter{t->t.date>=lo&&t.date<hi&&(day==""||day==t.date)&&
            (acc=="All accounts"||acc==t.account||acc==t.to)&&(kind=="All types"||kind==t.type)&&
            (cat=="All categories"||cat==t.category||cat=="Fees"&&t.fee>0)&&
            (q.isBlank()||"${t.note} ${t.tags} ${t.category} ${t.account} ${t.to} ${raw(t.amount)}".contains(q,true))}
    }
    val budgetRows=remember(all,m,s.month){
        val min=first.toString()
        val max=first.plusMonths(1).toString()
        all.filter{it.date>=min&&it.date<max}
    }
    val income=list.sumOf{it.income()};val spent=list.sumOf{it.spent()}
    val carry=if(s.carry&&!stats)all.filter{it.date<from.toString()}.sumOf{it.income()-it.spent()} else 0L
    fun shift(n:Long){
        when(mode){"Week"->start=LocalDate.parse(start).plusWeeks(n).toString();"Year","Monthly"->m=m.plusYears(n);else->m=m.plusMonths(n)}
    }
    fun toggle(t:Tx){selection=if(t.id in selection)selection-t.id else selection+t.id}
    BackHandler(selection.isNotEmpty()){selection=emptySet()}
    Column{
        Row(verticalAlignment=Alignment.CenterVertically){
            Action(Icons.Rounded.ChevronLeft,"Previous"){shift(-1)}
            Text(when(mode){"Week"->from.toString();"Custom"->"Custom range";"Year","Monthly"->m.year.toString();else->m.format(DateTimeFormatter.ofPattern("MMM yyyy"))},
                Modifier.weight(1f).clickable{m=period(LocalDate.now(),s.month);start=today()},fontSize=22.sp,fontWeight=FontWeight.Bold)
            Action(Icons.Rounded.ChevronRight,"Next"){shift(1)}
            Action(if(filter)Icons.Rounded.Close else Icons.Rounded.Search,"Search and filter"){filter=!filter}
        }
        if(selection.isNotEmpty())Row(verticalAlignment=Alignment.CenterVertically){
            Text("${selection.size} selected",Modifier.weight(1f))
            TextButton({selection=list.map{it.id}.toSet()}){Text("All")}
            Action(Icons.Rounded.ContentCopy,"Copy"){a.save(b,b.copy(rows=b.rows+b.rows.filter{it.id in selection}.map{it.copy(id=uid(),date=today())}));selection=emptySet()}
            Action(Icons.Rounded.Delete,"Delete"){confirm=true}
            Action(Icons.Rounded.Close,"Clear"){selection=emptySet()}
        }
        if(confirm)Confirm("Delete ${selection.size} entries?",{confirm=false}){a.save(b,b.copy(rows=b.rows.filterNot{it.id in selection}));selection=emptySet()}
        var dx by remember{mutableFloatStateOf(0f)}
        LazyColumn(Modifier.fillMaxSize().pointerInput(m,mode,start){detectHorizontalDragGestures(onDragStart={dx=0f},onDragEnd={if(abs(dx)>100)shift(if(dx>0)-1 else 1)}){_,delta->dx+=delta}},contentPadding=PaddingValues(bottom=100.dp)){
            item{
                if(filter)Panel{
                    Field("Search notes, tags, amounts",q){q=it}
                    Pick("Account",listOf("All accounts")+s.accounts.map{it.name},acc){acc=it}
                    Pick("Category",listOf("All categories","Fees")+s.cats.map{it.name},cat){cat=it}
                    Pick("Type",listOf("All types")+types,kind){kind=it}
                    TextButton({q="";cat="All categories";kind="All types";acc="All accounts";day="";filter=false}){Text("Clear filters")}
                }
                if(cat!="All categories"||day!=""||q!=""||acc!="All accounts"||kind!="All types") TextButton({cat="All categories";day="";acc="All accounts";kind="All types";q=""}){Text("Clear · "+listOf(cat,day,q,acc,kind).filter{it.isNotEmpty()&&!it.startsWith("All ")}.joinToString())}
                Summary(listOf("Income","Expenses",if(carry!=0L)"Balance with carry-over" else "Balance"),listOf(income,spent,income-spent+carry),s.decimals)
                Choices(if(stats)listOf("Month","Week","Year","Custom") else modes+"Custom",mode){mode=it}
                if(mode=="Custom"){DateField("From",start){start=it};DateField("Through",end){end=it}}
                if(stats){
                    Panel{
                        Choices(listOf("Spending","Income"),chart){chart=it;cat="All categories"}
                        Pie(list.groupBy{if(it.fee>0)"Fees" else it.category}.mapValues{(_,v)->v.sumOf{if(chart=="Income")it.income() else it.spent()}}){cat=it}
                        Hint("Last six months · ₹")
                        Trend((5 downTo 0).map{i->
                            val month=m.minusMonths(i.toLong());val lo=month.atDay(s.month).toString();val hi=month.plusMonths(1).atDay(s.month).toString()
                            month.month.name.take(3) to all.filter{it.date>=lo&&it.date<hi}.sumOf{if(chart=="Income")it.income() else it.spent()}
                        }){m=m.minusMonths(5L-it);mode="Month"}
                    }
                }
                if(mode=="Total"||stats&&mode=="Month")Panel{Heading("Budgets");Budgets(s,m,budgetRows)}
                if(mode=="Calendar")Panel{
                    val offset=(first.dayOfWeek.value-s.week+7)%7
                    val totals=list.groupBy{it.date}.mapValues{it.value.sumOf{t->t.spent()}}
                    Row{repeat(7){Text(DayOfWeek.of((s.week-1+it)%7+1).name.take(2),Modifier.weight(1f),fontSize=12.sp)}}
                    repeat((offset+(until.toEpochDay()-first.toEpochDay()).toInt()+6)/7){w->Row{
                        repeat(7){k->
                            val d=first.plusDays((w*7+k-offset).toLong())
                            Column(Modifier.weight(1f).height(44.dp).clickable{day=if(day==d.toString())"" else d.toString()}){
                                if(d>=first&&d<until){
                                    Text(d.dayOfMonth.toString(),color=if(day==d.toString())scheme.primary else scheme.onSurface)
                                    totals[d.toString()]?.let{Text((it/100).toString(),fontSize=10.sp,color=rose,maxLines=1)}
                                }
                            }
                        }
                    }}
                }
                if(list.isEmpty())Column(Modifier.fillMaxWidth().padding(vertical=38.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Icon(Icons.Rounded.ReceiptLong,null,Modifier.size(46.dp),tint=scheme.primary)
                    Text("No entries here",fontWeight=FontWeight.Bold)
                    Hint(if(stats)"Try a different period." else "Tap + to record a transaction.")
                }
            }
            val sections=list.groupBy{t->when(mode){
                "Monthly"->period(LocalDate.parse(t.date),s.month).toString()
                "Weekly"->"Week of "+LocalDate.parse(t.date).with(TemporalAdjusters.previousOrSame(DayOfWeek.of(s.week)))
                else->t.date
            }}
            sections.forEach{(label,rows)->
                item{
                    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.SpaceBetween){
                        Hint(if(label==today())"Today" else label)
                        Hint(money(rows.sumOf{it.income()-it.spent()}))
                    }
                    s.memos[label]?.let{Text(it,color=scheme.primary)}
                }
                items(rows,key={it.id}){t->Entry(t,s,t.id in selection,{if(selection.isEmpty())edit(t)else toggle(t)},{toggle(t)})}
            }
        }
    }
}
