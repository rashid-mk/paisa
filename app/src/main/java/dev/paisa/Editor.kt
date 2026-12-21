package dev.paisa
import android.content.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap

@Composable fun DateField(label:String,date:String,set:(String)->Unit){
    val ctx=LocalContext.current
    val d=LocalDate.parse(date)
    OutlinedButton(shape=RoundedCornerShape(14.dp),onClick={
        android.app.DatePickerDialog(ctx,{_,y,m,day->set(LocalDate.of(y,m+1,day).toString())},d.year,d.monthValue-1,d.dayOfMonth).show()
    }){
        Icon(Icons.Rounded.CalendarMonth,null,Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text((if(label.isBlank())"" else "$label  ")+d.format(DateTimeFormatter.ofPattern("d MMM yyyy")))
    }
}
@Composable fun NewEntryDialog(b:Book,entry:Tx,close:()->Unit,next:(Tx)->Unit){
    Dialog(
        onDismissRequest=close,
        properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false,
            dismissOnClickOutside=false)
    ){
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=12.dp,vertical=8.dp),
            contentAlignment=Alignment.Center){
            Surface(Modifier.widthIn(max=480.dp).heightIn(max=640.dp).fillMaxWidth(),
                shape=RoundedCornerShape(28.dp),color=scheme.surface){
                key(entry.id){Editor(b,entry,close,next,popup=true)}
            }
        }
    }
}

@Composable fun Editor(b:Book,initial:Tx,back:()->Unit,open:(Tx)->Unit,popup:Boolean=false){
    val a=app
    val editing=remember(initial.id){initial.amount!=0L && b.rows.any{it.id==initial.id}}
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
    val accounts=remember(b.s.accounts,t.account,t.to){
        b.s.accounts.filter{!it.hidden||it.name==t.account||it.name==t.to}.map{it.name}
    }
    val categories=remember(b.s.cats){b.s.cats.filterNot{it.hidden}.map{it.name}}
    val focus=LocalFocusManager.current
    val amountFocus=remember{FocusRequester()}
    val noteFocus=remember{FocusRequester()}
    var extras by remember{mutableStateOf(false)}
    var templates by remember{mutableStateOf(false)}
    val transfer=t.type=="Transfer"
    val ctx=LocalContext.current
    if(!popup)BackHandler(onBack=back)
    LaunchedEffect(initial.id){if(!editing && amount.isEmpty())amountFocus.requestFocus()}
    val invalidAmount=remember(amount){normaliseEntryAmount(amount)==null}
    fun save(next:Boolean){
        if(busy || invalidAmount)return
        busy=true
        scope.launch{
            try{
                require(amount.isNotBlank()){"Enter an amount first."}
                val value=calc(amount).stripTrailingZeros().toPlainString()
                val tx=t.copy(amount=minor(value,t.rate),original=value,fee=if(t.type=="Transfer")minor(fee.ifBlank{"0"})else 0L,
                    to=if(t.type=="Transfer")t.to else "",category=if(t.type=="Transfer")"" else t.category)
                tx.check(b.s)
                val split=repeat=="Installments"
                val n=if(repeat=="Once" || count.isEmpty())0 else count.toInt()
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
            }catch(e:Exception){message=when(e){
                is NumberFormatException,is ArithmeticException->"Check the calculation and try again."
                else->e.message?:"Check the amount and fields"
            }}
            busy=false
        }
    }
    val frame=if(popup)Modifier.fillMaxWidth().padding(vertical=6.dp)
        else Modifier.fillMaxSize().systemBarsPadding().imePadding()
    Column(frame.padding(horizontal=16.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            IconButton(back,enabled=!busy){
                if(popup)Icon(Icons.Rounded.Close,"Close new entry")
                else Icon(Icons.Rounded.ArrowBack,"Back")
            }
            Text(if(editing)"Edit entry" else "New entry",Modifier.weight(1f),
                style=MaterialTheme.typography.titleLarge)
            if(!editing){
                if(b.s.templates.isNotEmpty())Box{
                    if(popup)IconButton({templates=true}){Icon(Icons.Rounded.Bookmarks,"Saved entries")}
                    else TextButton({templates=true}){Text("Saved entries")}
                    DropdownMenu(templates,{templates=false},Modifier.heightIn(max=350.dp)){
                        b.s.templates.forEach{p->
                            DropdownMenuItem(text={Text(p.note.ifBlank{p.category.ifBlank{p.type}}+" · "+money(p.amount))},
                                onClick={templates=false;open(p.copy(id=uid(),date=today(),time=Tx().time))})
                        }
                    }
                }
                IconToggleButton(bookmark,{bookmark=it}){
                    Icon(if(bookmark)Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,"Save as a template")
                }
            }
        }
        Column(Modifier.weight(1f,fill=!popup).verticalScroll(rememberScrollState()).padding(vertical=4.dp),
            verticalArrangement=Arrangement.spacedBy(8.dp)){
            Choices(types,t.type){v->
                message=""
                t=t.copy(type=v,category=when{
                    v=="Income" -> "Salary"
                    t.category.isEmpty() || t.type=="Income" -> categories.firstOrNull{it=="Food"}?:categories.firstOrNull().orEmpty()
                    else -> t.category
                })
            }
            val tone=when(t.type){
                "Expense" -> Tone.Rose
                "Income","Refund" -> Tone.Lime
                else -> Tone.Sky
            }
            AmountInput(amount,t,tone,amountFocus,noteFocus){amount=it;message=""}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                EntryPick(if(transfer)"From" else "Account",accounts,t.account){
                    t=t.copy(account=it,to=if(transfer && it==t.to)t.account else t.to)
                    message=""
                }
                if(transfer)EntryPick("To",accounts-t.account,t.to){t=t.copy(to=it);message=""}
                else if(t.type!="Adjustment")EntryPick("Category",categories,t.category){t=t.copy(category=it);message=""}
            }
            if(transfer)Field("Transfer fee · INR",fee,true){fee=it;message=""}
            if(t.currency!="INR")Field("Rate to INR",t.rate,true){t=t.copy(rate=it);message=""}
            OutlinedTextField(t.note,{t=t.copy(note=it)},Modifier.fillMaxWidth().focusRequester(noteFocus),
                placeholder={Text("Add a note")},leadingIcon={Icon(Icons.Rounded.Edit,null)},
                singleLine=true,shape=RoundedCornerShape(16.dp),
                keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),
                keyboardActions=KeyboardActions(onDone={focus.clearFocus()}))
            val suggestions=remember(b.rows,t.note){
                if(t.note.isBlank()||t.note==initial.note)emptyList()
                else b.timeline.sorted.asSequence().take(500).map{it.note}
                    .filter{it.startsWith(t.note,true)&&it!=t.note}.distinct().take(4).toList()
            }
            if(suggestions.isNotEmpty())Row(Modifier.horizontalScroll(rememberScrollState())){
                suggestions.forEach{note->TextButton({t=t.copy(note=note);focus.clearFocus()}){Text(note)}}
            }
            FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
                itemVerticalAlignment=Alignment.CenterVertically){
                DateField("",t.date){t=t.copy(date=it)}
                TextButton({
                    val tm=LocalTime.parse(t.time)
                    android.app.TimePickerDialog(ctx,{_,h,m->t=t.copy(time=LocalTime.of(h,m).toString())},tm.hour,tm.minute,true).show()
                }){
                    Icon(Icons.Rounded.Schedule,"Change time",Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(t.time)
                }
                if(b.s.rates.size>1)Box{
                    var currencies by remember{mutableStateOf(false)}
                    TextButton({currencies=true}){Text(t.currency);Icon(Icons.Rounded.ExpandMore,"Currency")}
                    DropdownMenu(currencies,{currencies=false}){
                        b.s.rates.forEach{(currency,rate)->
                            DropdownMenuItem(text={Text(currency)},onClick={
                                currencies=false;t=t.copy(currency=currency,rate=rate)
                            })
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                FilledTonalButton({focus.clearFocus();extras=true},Modifier.weight(1f)){
                    Icon(Icons.Rounded.Tune,null,Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(when{
                        repeat!="Once" -> repeat
                        t.tags.isNotBlank() -> t.tags
                        editing -> "Tags"
                        else -> "Tags & repeat"
                    },maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                TextButton({focus.clearFocus();if(t.receipt.isBlank())picker.launch("image/*") else extras=true}){
                    Icon(Icons.Rounded.ReceiptLong,null,Modifier.size(19.dp))
                    Text(if(t.receipt.isBlank())" Add receipt" else " View receipt")
                }
            }
            if(!editing){
                val recent=remember(b.rows,t.type,accounts){
                    b.timeline.sorted.asSequence().take(300).filter{it.type==t.type && it.account in accounts}
                        .groupBy{it.account to if(transfer)it.to else it.category}.values
                        .sortedByDescending{it.size}.take(4).map{it.first()}
                }
                if(recent.isNotEmpty())Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    recent.forEach{r->AssistChip({t=t.copy(account=r.account,category=r.category,to=r.to)},
                        {Text(r.account+" · "+r.category.ifEmpty{r.to})},shape=CircleShape)}
                }
            }else{
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    TextButton({open(t.copy(id=uid(),date=today(),receipt=""))}){Text("Copy entry")}
                    TextButton({del=true}){Text("Delete",color=scheme.error)}
                }
            }
        }
        if(invalidAmount || message.isNotBlank()){
            val error=if(invalidAmount)"Enter an amount like 1250.50 without currency symbols or thousands separators." else message
            Text(error,color=scheme.error,style=MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.padding(vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilledTonalButton({save(true)},Modifier.weight(1f).heightIn(min=50.dp),enabled=!busy && !invalidAmount,
                contentPadding=PaddingValues(horizontal=8.dp)){Text("Save & next")}
            Button({save(false)},Modifier.weight(1f).heightIn(min=50.dp),enabled=!busy && !invalidAmount){
                Icon(Icons.Rounded.Check,null)
                Spacer(Modifier.width(6.dp))
                Text(if(busy)"Saving…" else "Save")
            }
        }
    }
    if(extras)AlertDialog(onDismissRequest={extras=false},title={Text("Entry details")},
        confirmButton={TextButton({extras=false}){Text("Done")}},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Field("Tags",t.tags){t=t.copy(tags=it)}
                if(!editing){
                    Pick("Repeat",listOf("Once","Daily","Weekly","Monthly","Yearly","Installments"),repeat){
                        if(it!=repeat)count=""
                        repeat=it
                    }
                    if(repeat!="Once"){
                        Field(if(repeat=="Installments")"Monthly payments" else "Number of payments",count,true){
                            if(it.all(Char::isDigit)&&it.length<=4)count=it
                        }
                        Hint(if(repeat=="Installments")"At least 2 payments for an INR expense." else "Leave blank to repeat indefinitely.")
                    }
                    Toggle("Save as a template",bookmark){bookmark=it}
                }
                if(t.receipt.isNotBlank()){
                    val photo by produceState<android.graphics.Bitmap?>(null,t.receipt){
                        value=withContext(Dispatchers.IO){BitmapFactory.decodeFile(a.photo(t.receipt).path,BitmapFactory.Options().apply{inSampleSize=3})}
                    }
                    photo?.let{Image(it.asImageBitmap(),"Receipt",Modifier.fillMaxWidth().heightIn(max=300.dp).clip(RoundedCornerShape(16.dp)))}
                    TextButton({t=t.copy(receipt="")}){Text("Remove receipt",color=scheme.error)}
                }
            }
        })
    if(del)Confirm("Delete this transaction?",{del=false}){a.save(b,b.copy(rows=b.rows-initial));back()}
}

@Composable private fun RowScope.EntryPick(label:String,options:List<String>,value:String,set:(String)->Unit){
    var expanded by remember{mutableStateOf(false)}
    Box(Modifier.weight(1f)){
        Surface({expanded=true},shape=RoundedCornerShape(16.dp),color=scheme.surface){
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Hint(label)
                    Text(value.ifBlank{"Choose"},style=MaterialTheme.typography.titleSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.ExpandMore,null,Modifier.size(20.dp))
            }
        }
        DropdownMenu(expanded,{expanded=false},Modifier.heightIn(max=320.dp)){
            options.forEach{option->DropdownMenuItem(text={Text(option)},onClick={set(option);expanded=false})}
        }
    }
}

@Composable private fun AmountInput(amount:String,t:Tx,tone:Tone,request:FocusRequester,next:FocusRequester,set:(String)->Unit){
    var expression by remember{mutableStateOf(false)}
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val preview=remember(amount,t.rate,t.currency){
        if(amount.length>80)null
        else if(t.currency!="INR" || amount.drop(1).any{it in "+-*/×÷"})
            runCatching{money(minor(amount,t.rate))}.getOrNull()
        else null
    }
    Row(Modifier.fillMaxWidth().clip(round).background(tone.fill)
        .clickable{request.requestFocus();keyboard?.show()}.padding(start=16.dp,end=6.dp),
        verticalAlignment=Alignment.CenterVertically){
        Text(if(t.currency=="INR")"₹" else t.currency,color=tone.text,style=MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical=6.dp)){
            BasicTextField(amount,{input->set(normaliseEntryAmount(input)?:input)},
                Modifier.fillMaxWidth().heightIn(min=48.dp).focusRequester(request)
                    .semantics{contentDescription="Amount in "+t.currency},
                singleLine=true,cursorBrush=SolidColor(tone.text),
                textStyle=MaterialTheme.typography.headlineMedium.copy(color=tone.text,fontWeight=FontWeight.Bold),
                keyboardOptions=KeyboardOptions(keyboardType=if(expression)KeyboardType.Ascii else KeyboardType.Decimal,
                    imeAction=ImeAction.Next),
                keyboardActions=KeyboardActions(onNext={next.requestFocus()}),
                decorationBox={field->
                    Box(contentAlignment=Alignment.CenterStart){
                        if(amount.isEmpty())Text("0.00",color=tone.text.copy(alpha=.55f),style=MaterialTheme.typography.headlineMedium)
                        field()
                    }
                })
            if(preview!=null)Text("= $preview",color=tone.text,style=MaterialTheme.typography.labelLarge)
        }
        if(amount.isNotEmpty() && t.type!="Adjustment")IconButton({
            set("");request.requestFocus();keyboard?.show()
        }){Icon(Icons.Rounded.Close,"Clear amount",tint=tone.text)}
        if(t.type=="Adjustment")IconButton({set(if(amount.startsWith("-"))amount.drop(1) else "-$amount")}){
            Text("±",color=tone.text,fontSize=22.sp)
        }
        IconButton({expression=!expression;request.requestFocus();keyboard?.show()}){
            Icon(if(expression)Icons.Rounded.Dialpad else Icons.Rounded.Calculate,
                if(expression)"Use decimal keyboard" else "Type a calculation",tint=tone.text)
        }
    }
}
