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

private fun groupIcon(group:String):ImageVector=when(group){
    "Cash"->Icons.Rounded.Payments
    "Bank"->Icons.Rounded.AccountBalance
    "Credit card"->Icons.Rounded.CreditCard
    "Debit card"->Icons.Rounded.AccountBalanceWallet
    "Savings"->Icons.Rounded.Savings
    "Investment"->Icons.Rounded.TrendingUp
    "Loan"->Icons.Rounded.RequestQuote
    "Insurance"->Icons.Rounded.HealthAndSafety
    else->Icons.Rounded.Wallet
}
@Composable fun Accounts(b:Book,form:(String)->Unit,edit:(Tx)->Unit){
    val balances=remember(b.rows,b.s.accounts){b.balances()}
    var selected by remember{mutableStateOf("")}
    var show by remember{mutableStateOf(false)}
    val account=b.s.accounts.firstOrNull{it.name==selected}
    BackHandler(account!=null){selected=""}
    if(account==null){
        val included=b.s.accounts.filterNot{it.exclude}.map{balances.getValue(it.name)}
        LazyColumn(contentPadding=PaddingValues(top=6.dp,bottom=110.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            item(key="head"){
                Column(verticalArrangement=Arrangement.spacedBy(12.dp),modifier=Modifier.padding(bottom=4.dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                        Heading("Accounts")
                        Surface(onClick={show=!show},shape=CircleShape,color=scheme.surfaceVariant.copy(alpha=.55f)){
                            Box(Modifier.size(40.dp),contentAlignment=Alignment.Center){Icon(if(show)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,"Show hidden",tint=scheme.onSurface)}
                        }
                    }
                    Summary(listOf("Assets","Liabilities","Net worth"),listOf(included.filter{it>0}.sum(),-included.filter{it<0}.sum(),included.sum()),b.s.decimals)
                }
            }
            b.s.accounts.filter{show||!it.hidden}.groupBy{it.group}.forEach{(group,accounts)->
                item(key="g:$group"){SectionLabel(group)}
                items(accounts,key={it.name}){ac->
                    Surface({selected=ac.name},shape=RoundedCornerShape(18.dp),color=scheme.surface,
                        border=BorderStroke(1.dp,scheme.outlineVariant.copy(alpha=.5f))){
                        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(42.dp).background(scheme.secondaryContainer,CircleShape),contentAlignment=Alignment.Center){
                                Icon(groupIcon(ac.group),null,tint=scheme.onSecondaryContainer,modifier=Modifier.size(21.dp))
                            }
                            Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                                Text(ac.name,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.bodyLarge)
                                if(ac.exclude)Hint("Excluded")
                                if(ac.hidden)Hint("Hidden")
                            }
                            Text(money(balances.getValue(ac.name)),fontWeight=FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }else AccountDetail(b,account,balances,{selected=""},{form(selected)},edit)
}
@Composable fun AccountDetail(b:Book,account:Account,balances:Map<String,Long>,back:()->Unit,form:()->Unit,edit:(Tx)->Unit){
    val selected=account.name
    val history=remember(b.rows,selected){b.rows.filter{it.account==selected||it.to==selected}.sortedByDescending{it.date}}
    val trend=remember(history,selected,account){
        (5 downTo 0).map{i->
            val m=YearMonth.now().minusMonths(i.toLong())
            m.month.name.take(3) to account.opening.plus(history.filter{it.date<=m.atEndOfMonth().toString()}.sumOf{it.change(selected)})
        }
    }
    LazyColumn(contentPadding=PaddingValues(top=6.dp,bottom=110.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        item(key="head"){
            Column(verticalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.padding(bottom=4.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Surface(onClick=back,shape=CircleShape,color=scheme.surfaceVariant.copy(alpha=.6f)){
                        Box(Modifier.size(40.dp),contentAlignment=Alignment.Center){Icon(Icons.Rounded.ArrowBack,"Back",tint=scheme.onSurface)}
                    }
                    Heading(selected,Modifier.weight(1f).padding(start=10.dp))
                    Surface(onClick=form,shape=CircleShape,color=scheme.surfaceVariant.copy(alpha=.6f)){
                        Box(Modifier.size(40.dp),contentAlignment=Alignment.Center){Icon(Icons.Rounded.Edit,"Edit",tint=scheme.onSurface)}
                    }
                }
                Panel{
                    Text("Current balance",style=MaterialTheme.typography.labelLarge,color=scheme.onSurfaceVariant)
                    Text(money(balances.getValue(selected),b.s.decimals),style=MaterialTheme.typography.headlineMedium)
                    if(account.payer!="")Hint("Closes on ${account.closing} · Due on ${account.due} from ${account.payer}")
                    HorizontalDivider(color=scheme.outlineVariant.copy(alpha=.5f))
                    Hint("Month-end balances · ₹")
                    Trend(trend,range=true,format={compactMoney(it)})
                    TextButton({edit(Tx(account=selected,type="Adjustment",category="Balance correction"))}){Text("Adjust balance")}
                }
            }
        }
        items(history,key={it.id},contentType={"entry"}){t->Entry(t,b.s,false,{edit(t)})}
    }
}
@Composable fun AccountForm(b:Book,name:String,back:()->Unit){
    val app=app
    val old=b.s.accounts.find{it.name==name}
    var a by remember{mutableStateOf(old?:Account())}
    var opening by remember{mutableStateOf(raw(a.opening))}
    var message by remember{mutableStateOf("")}
    val options=b.s.accounts.map{it.name}-name
    Page(if(old==null)"New account" else "Edit account",back){
        Panel{
            SectionLabel(if(old==null)"Account details" else "Rename or adjust")
            if(old==null)Field("Name",a.name){a=a.copy(name=it)}else Heading(name)
            Choices(groups,a.group){a=a.copy(group=it,payer="")}
            Field("Account group",a.group){a=a.copy(group=it)}
            Field("Opening balance · INR",opening){opening=it}
            Hint("Use negative amounts for money owed.")
        }
        Panel{
            SectionLabel("Visibility")
            Toggle("Hide from lists",a.hidden){a=a.copy(hidden=it)}
            Toggle("Exclude from net worth",a.exclude){a=a.copy(exclude=it)}
        }
        if(a.group=="Credit card")Panel{
            SectionLabel("Card settlement")
            Pick("Pay from",listOf("Manual")+options,a.payer.ifBlank{"Manual"}){a=a.copy(payer=if(it=="Manual")"" else it,since=today())}
            val days=(1..31).map{it.toString()}
            Pick("Statement day",days,a.closing.toString()){a=a.copy(closing=it.toInt())}
            Pick("Due day",days,a.due.toString()){a=a.copy(due=it.toInt())}
            Hint("Creates a ledger transfer only. No money is moved at your bank.")
        }
        if(message.isNotBlank())Text(message,color=scheme.error)
        Button(modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(18.dp),onClick={
            try{
                val updated=a.copy(name=a.name.trim(),opening=minor(opening))
                require(updated.name.isNotBlank()&&updated.name !in options&&updated.group.isNotBlank())
                val s=b.s.copy(accounts=if(old==null)b.s.accounts+updated else b.s.accounts.map{if(it==old)updated else it})
                app.save(b,b.copy(s=s));back()
            }catch(_:Exception){message="Use a unique name, a group and a valid balance."}
        }){Text("Save account")}
    }
}
@Composable fun More(select:(String)->Unit){
    val sections=listOf(
        "Money" to listOf("Categories" to Icons.Rounded.Category,"Budgets" to Icons.Rounded.Savings,"Templates" to Icons.Rounded.Star,
            "Schedules" to Icons.Rounded.Repeat,"Day notes" to Icons.Rounded.EventNote,"Currencies" to Icons.Rounded.CurrencyExchange),
        "Data and devices" to listOf("Import & backup" to Icons.Rounded.Backup,"PC Manager" to Icons.Rounded.Computer),
        "App" to listOf("Security" to Icons.Rounded.Lock,"Preferences" to Icons.Rounded.Tune))
    LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp),contentPadding=PaddingValues(top=10.dp,bottom=110.dp)){
        item(key="head"){
            Column(Modifier.padding(bottom=6.dp)){
                Text("Paisa",style=MaterialTheme.typography.headlineMedium)
                Hint("Personal money manager")
            }
        }
        sections.forEach{(title,entries)->
            item(key="s:$title"){SectionLabel(title)}
            items(entries,key={it.first}){(name,icon)->
                Surface({select(name)},shape=RoundedCornerShape(18.dp),color=scheme.surface,
                    border=BorderStroke(1.dp,scheme.outlineVariant.copy(alpha=.5f))){
                    Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.size(42.dp).background(scheme.secondaryContainer,CircleShape),contentAlignment=Alignment.Center){
                            Icon(icon,null,tint=scheme.onSecondaryContainer,modifier=Modifier.size(21.dp))
                        }
                        Text(name,Modifier.weight(1f).padding(start=14.dp),style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.Medium)
                        Icon(Icons.Rounded.ChevronRight,null,tint=scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
@Composable fun Tools(b:Book,page:String,back:()->Unit,edit:(Tx)->Unit){
    val a=app
    val s=b.s
    fun set(next:Settings){a.save(b,b.copy(s=next))}
    var name by remember{mutableStateOf("")}
    var value by remember{mutableStateOf("")}
    var date by remember{mutableStateOf(today())}
    var choice by remember{mutableStateOf("")}
    var toggle by remember{mutableStateOf(false)}
    val request=rememberLauncherForActivityResult(RequestPermission()){}
    Page(page,back){
        when(page){
            "Import & backup"->Files(b)
            "Preferences"->{
                Panel{
                    SectionLabel("Appearance")
                    Hint("Theme")
                    Choices(listOf("System","Light","Dark"),s.dark){set(s.copy(dark=it))}
                    Hint("Accent colour")
                    Choices(listOf("Teal","Blue","Plum","Dynamic"),s.accent){set(s.copy(accent=it))}
                    Hint("Quick-add widget")
                    Choices(listOf("Forest","Ink","Plum","Glass"),s.widget){set(s.copy(widget=it))}
                }
                Panel{
                    SectionLabel("Layout")
                    Pick("Start view",modes,s.start){set(s.copy(start=it))}
                    Pick("Month starts on",(1..28).map{it.toString()},s.month.toString()){set(s.copy(month=it.toInt()))}
                    Pick("Week starts on",DayOfWeek.values().map{it.name},DayOfWeek.of(s.week).name){set(s.copy(week=DayOfWeek.valueOf(it).value))}
                }
                Panel{
                    SectionLabel("Numbers and reminders")
                    Toggle("Show paise",s.decimals){set(s.copy(decimals=it))}
                    Toggle("Carry balance forward",s.carry){set(s.copy(carry=it))}
                    Toggle("Daily reminder",s.reminder){
                        if(it&&android.os.Build.VERSION.SDK_INT>=33)request.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        set(s.copy(reminder=it))
                    }
                }
            }
            "Security"->Panel{
                var enabled by remember{mutableStateOf(a.secure())}
                var bio by remember{mutableStateOf(a.prefs.getBoolean("bio",false))}
                SectionLabel(if(enabled)"Change PIN" else "App lock")
                Hint(if(enabled)"Biometric unlock is available with a PIN." else "Add a 6+ digit PIN to lock the app.")
                if(enabled)Field("Current PIN",name,true,true){name=it}
                Field("New PIN · 6 or more digits",value,true,true){value=it}
                Field("Repeat PIN",choice,true,true){choice=it}
                if(enabled)Toggle("Biometric unlock",bio){bio=it}
                if(enabled)Hint("Leave both new PIN fields blank to remove the lock.")
                Button(modifier=Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(16.dp),onClick={a.launch{
                    require(!enabled||a.verify(name)){"Current PIN is incorrect"}
                    require(value==choice&&(enabled&&value.isEmpty()||value.matches(Regex("[0-9]{6,24}")))){"Check the new PIN"}
                    a.pin(value)
                    a.prefs.edit().putBoolean("bio",bio&&value.isNotEmpty()).commit()
                    withContext(Dispatchers.Main){back()}
                }}){Text("Save security")}
            }
            "Categories"->{
                Panel{
                    SectionLabel("New category")
                    Field("Category",name){name=it}
                    Field("Icon or emoji",value){value=it}
                    Pick("Parent",listOf("None")+s.cats.filter{" › " !in it.name}.map{it.name},choice.ifBlank{"None"}){choice=if(it=="None")"" else it}
                    Button(modifier=Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp),onClick={
                        val label=(if(choice=="")"" else "$choice › ")+name.trim()
                        if(name.isNotBlank()&&"|" !in label&&s.cats.none{it.name==label}){
                            set(s.copy(cats=s.cats+Category(label,value.ifEmpty{"•"})));name="";value=""
                        }
                    }){Text("Add category")}
                }
                Panel{
                    SectionLabel("Categories")
                    s.cats.forEachIndexed{i,c->
                        Row(Modifier.fillMaxWidth().padding(vertical=2.dp),verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(36.dp).background(scheme.secondaryContainer,CircleShape),contentAlignment=Alignment.Center){Text(c.icon,fontSize=17.sp)}
                            Text(c.name,Modifier.weight(1f).padding(start=10.dp),fontWeight=FontWeight.Medium)
                            if(i>0)Action(Icons.Rounded.ArrowUpward,"Move up"){set(s.copy(cats=s.cats.toMutableList().apply{add(i-1,removeAt(i))}))}
                            Action(if(c.hidden)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,"Toggle visibility"){
                                set(s.copy(cats=s.cats.map{if(it==c)c.copy(hidden=!c.hidden)else it}))
                            }
                        }
                    }
                }
            }
            "Budgets"->Panel{
                SectionLabel("Monthly budget")
                Pick("Category",s.cats.map{it.name},choice){choice=it}
                Field("Budget · ₹",value,true){value=it}
                Toggle("Only one month",toggle){toggle=it}
                if(toggle)DateField("Month",date){date=it}
                Button(modifier=Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp),onClick={
                    val n=runCatching{minor(value)}.getOrNull()
                    if(n!=null&&n>0&&choice!=""){
                        val k=(if(toggle)date.take(7)+"|" else "")+choice
                        set(s.copy(budgets=s.budgets+(k to n)));value=""
                    }else a.error.value="Choose a category and positive limit"
                }){Text("Set budget")}
                s.budgets.forEach{(k,v)->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(k.replace("|"," · ")+"  "+money(v),Modifier.weight(1f),fontWeight=FontWeight.Medium)
                    Action(Icons.Rounded.Delete,"Remove"){set(s.copy(budgets=s.budgets-k))}
                }}
            }
            "Day notes"->Panel{
                SectionLabel("Note for a day")
                DateField("Day",date){date=it;value=s.memos[it]?:""}
                Field("Memo",value){value=it}
                Choices(listOf("🟢","🔵","🟠","🟣"),choice){choice=it}
                Button(modifier=Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp),onClick={set(s.copy(memos=s.memos+(date to "$choice $value")))}){Text("Save note")}
                s.memos.toSortedMap().forEach{(k,v)->TextButton({date=k;value=v;choice=""}){Text("$k  $v")}}
            }
            "Currencies"->Panel{
                SectionLabel("Currency rate")
                Field("Currency code",name){name=it.uppercase().take(3)}
                Field("INR per unit",value,true){value=it}
                Button(modifier=Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp),onClick={
                    if(name.matches(Regex("[A-Z]{3}"))&&name!="INR"&&(value.toBigDecimalOrNull()?.signum()==1)){
                        set(s.copy(rates=s.rates+(name to value)));value="";name=""
                    }
                }){Text("Save rate")}
                s.rates.forEach{(k,v)->Text("$k · ₹$v",fontWeight=FontWeight.Medium)}
                Hint("Rates are saved on each entry. Updating a rate preserves history.")
            }
            "Templates"->{
                if(s.templates.isEmpty())Panel{Hint("Enable Save as a template in the entry form.")}
                s.templates.forEach{t->
                    Entry(t,s,false,{edit(t.copy(id=uid(),date=today(),time=Tx().time))})
                    TextButton({set(s.copy(templates=s.templates-t))}){Text("Remove template")}
                }
            }
            "Schedules"->{
                if(s.rules.isEmpty())Panel{Hint("Choose a schedule when adding an entry.")}
                s.rules.forEach{r->Panel{
                    Text(r.item.note.ifEmpty{r.item.category}+" · "+money(r.item.amount),fontWeight=FontWeight.SemiBold)
                    Hint(r.interval+" · Next "+r.date(r.next))
                    if(r.count>0)Hint("${r.next} of ${r.count} posted")
                    if(r.split)Hint(money((r.next until r.count).sumOf{r.entry(it).amount})+" remaining")
                    TextButton({set(s.copy(rules=s.rules-r))}){Text("Stop future entries")}
                }}
            }
        }
    }
}
