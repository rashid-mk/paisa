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

@Composable fun Accounts(b:Book,form:(String)->Unit,edit:(Tx)->Unit){
    val balances=remember(b){b.balances()}
    val included=b.s.accounts.filterNot{it.exclude}.map{balances.getValue(it.name)}
    var selected by remember{mutableStateOf("")}
    var show by remember{mutableStateOf(false)}
    val account=b.s.accounts.firstOrNull{it.name==selected}
    BackHandler(account!=null){selected=""}
    LazyColumn(contentPadding=PaddingValues(bottom=100.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        if(account==null){
            item{
                Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                    Heading("Accounts")
                    Action(if(show)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,"Show hidden"){show=!show}
                }
                Summary(listOf("Assets","Liabilities","Net worth"),listOf(included.filter{it>0}.sum(),-included.filter{it<0}.sum(),included.sum()))
            }
            b.s.accounts.filter{show||!it.hidden}.groupBy{it.group}.forEach{(group,accounts)->
                item{Text(group,Modifier.padding(top=14.dp),fontWeight=FontWeight.Bold)}
                items(accounts){ac->
                    Surface({selected=ac.name},shape=round){
                        Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Rounded.AccountBalanceWallet,null,tint=scheme.primary)
                            Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                                Text(ac.name,fontWeight=FontWeight.Medium)
                                if(ac.exclude)Hint("Excluded")
                                if(ac.hidden)Hint("Hidden")
                            }
                            Text(money(balances.getValue(ac.name)),fontWeight=FontWeight.Bold)
                        }
                    }
                }
            }
        }else{
            val history=b.rows.filter{it.account==selected||it.to==selected}.sortedByDescending{it.date}
            item{
                Row(verticalAlignment=Alignment.CenterVertically){
                    Action(Icons.Rounded.ArrowBack,"Back"){selected=""}
                    Heading(selected)
                    Action(Icons.Rounded.Edit,"Edit"){form(selected)}
                }
                Panel{
                    Hint("Current balance")
                    Heading(money(balances.getValue(selected)))
                    if(account.payer!="")Hint("Closes on ${account.closing} · Due on ${account.due} from ${account.payer}")
                    Hint("Month-end balances · ₹")
                    Trend((5 downTo 0).map{i->
                        val m=YearMonth.now().minusMonths(i.toLong())
                        m.month.name.take(3) to account.opening.plus(history.filter{it.date<=m.atEndOfMonth().toString()}.sumOf{it.change(selected)})
                    })
                    TextButton({edit(Tx(account=selected,type="Adjustment",category="Balance correction"))}){Text("Adjust balance")}
                }
            }
            items(history,key={it.id}){t->Hint(t.date);Entry(t,b.s,false,{edit(t)})}
        }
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
            if(old==null)Field("Name",a.name){a=a.copy(name=it)}else Heading(name)
            Choices(groups,a.group){a=a.copy(group=it,payer="")}
            Field("Account group",a.group){a=a.copy(group=it)}
            Field("Opening balance · INR",opening){opening=it}
            Hint("Use negative amounts for money owed.")
            Toggle("Hide from lists",a.hidden){a=a.copy(hidden=it)}
            Toggle("Exclude from net worth",a.exclude){a=a.copy(exclude=it)}
            if(a.group=="Credit card"){
                Pick("Pay from",listOf("Manual")+options,a.payer.ifBlank{"Manual"}){a=a.copy(payer=if(it=="Manual")"" else it,since=today())}
                val days=(1..31).map{it.toString()}
                Pick("Statement day",days,a.closing.toString()){a=a.copy(closing=it.toInt())}
                Pick("Due day",days,a.due.toString()){a=a.copy(due=it.toInt())}
                Hint("Creates a ledger transfer only. No money is moved at your bank.")
            }
            Text(message,color=scheme.error)
            Button({
                try{
                    val updated=a.copy(name=a.name.trim(),opening=minor(opening))
                    require(updated.name.isNotBlank()&&updated.name !in options&&updated.group.isNotBlank())
                    val s=b.s.copy(accounts=if(old==null)b.s.accounts+updated else b.s.accounts.map{if(it==old)updated else it})
                    app.save(b,b.copy(s=s));back()
                }catch(_:Exception){message="Use a unique name, a group and a valid balance."}
            }){Text("Save account")}
        }
    }
}
@Composable fun More(select:(String)->Unit){
    val pages=listOf("Categories" to Icons.Rounded.Category,"Budgets" to Icons.Rounded.Savings,"Templates" to Icons.Rounded.Star,
        "Schedules" to Icons.Rounded.Repeat,"Day notes" to Icons.Rounded.EventNote,"Currencies" to Icons.Rounded.CurrencyExchange,
        "Import & backup" to Icons.Rounded.Backup,"PC Manager" to Icons.Rounded.Computer,"Security" to Icons.Rounded.Lock,"Preferences" to Icons.Rounded.Tune)
    LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp),contentPadding=PaddingValues(vertical=16.dp)){
        item{Heading("Paisa");Hint("Personal money manager")}
        items(pages){(name,icon)->
            Surface({select(name)},shape=RoundedCornerShape(16.dp)){
                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                    Icon(icon,null,tint=scheme.primary)
                    Text(name,Modifier.weight(1f).padding(start=16.dp))
                    Icon(Icons.Rounded.ChevronRight,null)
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
            "Preferences"->Panel{
                Hint("Theme")
                Choices(listOf("System","Light","Dark"),s.dark){set(s.copy(dark=it))}
                Choices(listOf("Teal","Blue","Plum"),s.accent){set(s.copy(accent=it))}
                Hint("Quick-add widget")
                Choices(listOf("Forest","Ink","Plum","Glass"),s.widget){set(s.copy(widget=it))}
                Pick("Start view",modes,s.start){set(s.copy(start=it))}
                Pick("Month starts on",(1..28).map{it.toString()},s.month.toString()){set(s.copy(month=it.toInt()))}
                Pick("Week starts on",DayOfWeek.values().map{it.name},DayOfWeek.of(s.week).name){set(s.copy(week=DayOfWeek.valueOf(it).value))}
                Toggle("Show paise",s.decimals){set(s.copy(decimals=it))}
                Toggle("Carry balance forward",s.carry){set(s.copy(carry=it))}
                Toggle("Daily reminder",s.reminder){
                    if(it&&android.os.Build.VERSION.SDK_INT>=33)request.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    set(s.copy(reminder=it))
                }
            }
            "Security"->Panel{
                var enabled by remember{mutableStateOf(a.secure())}
                var bio by remember{mutableStateOf(a.prefs.getBoolean("bio",false))}
                if(enabled)Field("Current PIN",name,true,true){name=it}
                Field("New PIN · 6 or more digits",value,true,true){value=it}
                Field("Repeat PIN",choice,true,true){choice=it}
                if(enabled)Toggle("Biometric unlock",bio){bio=it}
                if(enabled)Hint("Leave both new PIN fields blank to remove the lock.")
                Button({a.launch{
                    require(!enabled||a.verify(name)){"Current PIN is incorrect"}
                    require(value==choice&&(enabled&&value.isEmpty()||value.matches(Regex("[0-9]{6,24}")))){"Check the new PIN"}
                    a.pin(value)
                    a.prefs.edit().putBoolean("bio",bio&&value.isNotEmpty()).commit()
                    withContext(Dispatchers.Main){back()}
                }}){Text("Save security")}
            }
            "Categories"->{
                Panel{
                    Field("Category",name){name=it}
                    Field("Icon or emoji",value){value=it}
                    Pick("Parent",listOf("None")+s.cats.filter{" › " !in it.name}.map{it.name},choice.ifBlank{"None"}){choice=if(it=="None")"" else it}
                    Button({
                        val label=(if(choice=="")"" else "$choice › ")+name.trim()
                        if(name.isNotBlank()&&"|" !in label&&s.cats.none{it.name==label}){
                            set(s.copy(cats=s.cats+Category(label,value.ifEmpty{"•"})));name="";value=""
                        }
                    }){Text("Add category")}
                }
                s.cats.forEachIndexed{i,c->
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(c.icon+" "+c.name,Modifier.weight(1f))
                        if(i>0)Action(Icons.Rounded.ArrowUpward,"Move up"){set(s.copy(cats=s.cats.toMutableList().apply{add(i-1,removeAt(i))}))}
                        Action(if(c.hidden)Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,"Toggle visibility"){
                            set(s.copy(cats=s.cats.map{if(it==c)c.copy(hidden=!c.hidden)else it}))
                        }
                    }
                }
            }
            "Budgets"->Panel{
                Pick("Category",s.cats.map{it.name},choice){choice=it}
                Field("Budget · ₹",value,true){value=it}
                Toggle("Only one month",toggle){toggle=it}
                if(toggle)DateField("Month",date){date=it}
                Button({
                    val n=runCatching{minor(value)}.getOrNull()
                    if(n!=null&&n>0&&choice!=""){
                        val k=(if(toggle)date.take(7)+"|" else "")+choice
                        set(s.copy(budgets=s.budgets+(k to n)));value=""
                    }else a.error.value="Choose a category and positive limit"
                }){Text("Set budget")}
                s.budgets.forEach{(k,v)->Row(verticalAlignment=Alignment.CenterVertically){
                    Text(k.replace("|"," · ")+"  "+money(v),Modifier.weight(1f))
                    Action(Icons.Rounded.Delete,"Remove"){set(s.copy(budgets=s.budgets-k))}
                }}
            }
            "Day notes"->Panel{
                DateField("Day",date){date=it;value=s.memos[it]?:""}
                Field("Memo",value){value=it}
                Choices(listOf("🟢","🔵","🟠","🟣"),choice){choice=it}
                Button({set(s.copy(memos=s.memos+(date to "$choice $value")))}){Text("Save note")}
                s.memos.toSortedMap().forEach{(k,v)->TextButton({date=k;value=v;choice=""}){Text("$k  $v")}}
            }
            "Currencies"->Panel{
                Field("Currency code",name){name=it.uppercase().take(3)}
                Field("INR per unit",value,true){value=it}
                Button({
                    if(name.matches(Regex("[A-Z]{3}"))&&name!="INR"&&(value.toBigDecimalOrNull()?.signum()==1)){
                        set(s.copy(rates=s.rates+(name to value)));value="";name=""
                    }
                }){Text("Save rate")}
                s.rates.forEach{(k,v)->Text("$k · ₹$v")}
                Hint("Rates are saved on each entry. Updating a rate preserves history.")
            }
            "Templates"->{
                if(s.templates.isEmpty())Hint("Enable Save as a template in the entry form.")
                s.templates.forEach{t->
                    Entry(t,s,false,{edit(t.copy(id=uid(),date=today(),time=Tx().time))})
                    TextButton({set(s.copy(templates=s.templates-t))}){Text("Remove template")}
                }
            }
            "Schedules"->{
                if(s.rules.isEmpty())Hint("Choose a schedule when adding an entry.")
                s.rules.forEach{r->Panel{
                    Text(r.item.note.ifEmpty{r.item.category}+" · "+money(r.item.amount))
                    Hint(r.interval+" · Next "+r.date(r.next))
                    if(r.count>0)Hint("${r.next} of ${r.count} posted")
                    if(r.split)Hint(money((r.next until r.count).sumOf{r.entry(it).amount})+" remaining")
                    TextButton({set(s.copy(rules=s.rules-r))}){Text("Stop future entries")}
                }}
            }
        }
    }
}
