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
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap

@Composable fun DateField(label:String,date:String,set:(String)->Unit){
    val ctx=LocalContext.current
    val d=LocalDate.parse(date)
    OutlinedButton({
        android.app.DatePickerDialog(ctx,{_,y,m,day->set(LocalDate.of(y,m+1,day).toString())},d.year,d.monthValue-1,d.dayOfMonth).show()
    }){Text("$label  "+d.format(DateTimeFormatter.ofPattern("d MMM yyyy")))}
}
@Composable fun Editor(b:Book,initial:Tx,back:()->Unit,open:(Tx)->Unit){
    val a=app
    val editing=b.rows.any{it.id==initial.id}
    var t by remember{mutableStateOf(initial)}
    var amount by remember{mutableStateOf(initial.original.ifEmpty{if(initial.amount==0L)"" else raw(initial.amount)})}
    var fee by remember{mutableStateOf(raw(initial.fee))}
    var repeat by remember{mutableStateOf("Once")}
    var count by remember{mutableStateOf("")}
    var bookmark by remember{mutableStateOf(false)}
    var del by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val picker=rememberLauncherForActivityResult(GetContent()){uri->
        if(uri!=null) a.launch{
            val id=uid()
            val bytes=a.contentResolver.openInputStream(uri)!!.use{it.limited(10*1024*1024)}
            a.photo(id).writeBytes(bytes)
            withContext(Dispatchers.Main){t=t.copy(receipt=id)}
        }
    }
    val accounts=b.s.accounts.filter{!it.hidden||it.name==t.account||it.name==t.to}.map{it.name}
    fun save(next:Boolean){
        if(busy)return
        busy=true
        scope.launch{
            try{
                val value=calc(amount).stripTrailingZeros().toPlainString()
                val tx=t.copy(amount=minor(value,t.rate),original=value,fee=if(t.type=="Transfer")minor(fee.ifBlank{"0"})else 0L,
                    to=if(t.type=="Transfer")t.to else "",category=if(t.type=="Transfer")"" else t.category)
                tx.check(b.s)
                val split=repeat=="Installments"
                val n=if(count.isEmpty())0 else count.toInt()
                require(n in 0..1200)
                require(!split||n>=2&&tx.amount>=n&&tx.currency=="INR"&&tx.type=="Expense"){"Installments need an INR expense and at least two payments"}
                withContext(Dispatchers.IO){
                    a.update{old->
                        require(old.rows.find{it.id==tx.id}==if(editing)initial else null){"Transaction changed. Reopen it."}
                        val settings=if(bookmark)old.s.copy(templates=old.s.templates+tx.copy(id=uid(),receipt="")) else old.s
                        if(repeat=="Once") Book(settings,listOf(tx)+old.rows.filterNot{it.id==tx.id})
                        else old.copy(s=settings.copy(rules=settings.rules+Rule(tx,if(split)"Monthly" else repeat,n,split=split))).advance()
                    }
                }
                if(next)open(Tx(type=tx.type,account=tx.account,category=tx.category,to=tx.to,date=tx.date))else back()
            }catch(e:Exception){message=e.message?:"Check the amount and fields"}
            busy=false
        }
    }
    Page(if(editing)"Edit entry" else "New entry",back){
        Choices(types,t.type){v->t=t.copy(type=v,category=if(v=="Income")"Salary" else if(t.category.isEmpty())"Food" else t.category)}
        if(!editing && b.s.templates.isNotEmpty()){
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                b.s.templates.forEach{p->AssistChip({open(p.copy(id=uid(),date=today(),time=Tx().time))},{Text("★ "+p.note.ifBlank{p.category}+"  "+money(p.amount))})}
            }
        }
        Surface(color=ink,shape=round){
            Column(Modifier.fillMaxWidth().padding(16.dp)){
                Text(t.currency,color=lime,fontSize=13.sp)
                Text(amount.ifEmpty{"0"},fontSize=32.sp,fontWeight=FontWeight.Bold,color=Color.White)
                Text(runCatching{money(minor(amount,t.rate))}.getOrDefault(" "),color=lime)
            }
        }
        for(row in listOf("789÷","456×","123-",".0⌫+")){
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                row.forEach{c->
                    Surface({amount=if(c=='⌫')amount.dropLast(1)else (amount+c).take(80)},Modifier.weight(1f).height(44.dp),shape=RoundedCornerShape(14.dp),
                        color=if(c in "+-×÷")scheme.primaryContainer else scheme.surface){
                        Box(contentAlignment=Alignment.Center){Text(c.toString(),fontSize=21.sp,fontWeight=FontWeight.Medium)}
                    }
                }
            }
        }
        Pick(if(t.type=="Transfer")"From" else "Account",accounts,t.account){t=t.copy(account=it)}
        if(t.type=="Transfer"){
            Pick("To",accounts-t.account,t.to){t=t.copy(to=it)}
            Field("Transfer fee · INR",fee,true){fee=it}
        }else if(t.type!="Adjustment"){
            Pick("Category",b.s.cats.filterNot{it.hidden}.map{it.name},t.category){t=t.copy(category=it)}
        }
        if(message.isNotBlank())Text(message,color=scheme.error)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button({save(false)},Modifier.weight(1f),enabled=!busy){Text("Save")}
            OutlinedButton({save(true)},Modifier.weight(1.45f),enabled=!busy){Text("Save & add next")}
        }
        val recent=remember(b,t.type){b.rows.filter{it.type==t.type&&it.account in accounts}.groupBy{it.account to it.category}.entries.sortedByDescending{it.value.size}.take(4).map{it.value.first()}}
        if(recent.isNotEmpty()&& !editing){
            Hint("Frequent combinations")
            Row(Modifier.horizontalScroll(rememberScrollState())){recent.forEach{r->TextButton({t=t.copy(account=r.account,category=r.category,to=r.to)}){Text(r.account+" · "+r.category.ifEmpty{r.to})}}}
        }
        Row(verticalAlignment=Alignment.CenterVertically){
            DateField("Date",t.date){t=t.copy(date=it)}
            val ctx=LocalContext.current
            TextButton({
                val tm=LocalTime.parse(t.time)
                android.app.TimePickerDialog(ctx,{_,h,m->t=t.copy(time=LocalTime.of(h,m).toString())},tm.hour,tm.minute,true).show()
            }){Text(t.time)}
        }
        Field("Note",t.note){t=t.copy(note=it)}
        if(t.note.isNotBlank())Choices(b.rows.asSequence().map{it.note}.filter{it.startsWith(t.note,true)&&it!=t.note}.distinct().take(4).toList(),""){t=t.copy(note=it)}
        Field("Tags",t.tags){t=t.copy(tags=it)}
        Pick("Currency",b.s.rates.keys.toList(),t.currency){t=t.copy(currency=it,rate=b.s.rates.getValue(it))}
        if(t.currency!="INR")Field("Rate to INR",t.rate,true){t=t.copy(rate=it)}
        if(!editing){
            Pick("Schedule",listOf("Once","Daily","Weekly","Monthly","Yearly","Installments"),repeat){repeat=it}
            if(repeat!="Once")Field("Payments · 0 for unlimited repeats",count,true){count=it}
        }
        Toggle("Save as a template",bookmark){bookmark=it}
        OutlinedButton({picker.launch("image/*")}){Text("Attach receipt")}
        if(t.receipt.isNotBlank()){
            val photo by produceState<android.graphics.Bitmap?>(null,t.receipt){
                value=withContext(Dispatchers.IO){BitmapFactory.decodeFile(a.photo(t.receipt).path,BitmapFactory.Options().apply{inSampleSize=3})}
            }
            photo?.let{Image(it.asImageBitmap(),"Receipt",Modifier.fillMaxWidth().heightIn(max=500.dp))}
            TextButton({t=t.copy(receipt="")}){Text("Remove receipt")}
        }
        if(editing){
            Row{
                TextButton({open(t.copy(id=uid(),date=today(),receipt=""))}){Text("Copy entry")}
                TextButton({del=true}){Text("Delete",color=scheme.error)}
            }
        }
        if(del)Confirm("Delete this transaction?",{del=false}){a.save(b,b.copy(rows=b.rows-initial));back()}
        Button({save(false)},Modifier.fillMaxWidth(),enabled=!busy){Text("Save entry")}
    }
}
