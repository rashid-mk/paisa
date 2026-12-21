package dev.paisa
import java.math.BigDecimal
import java.math.RoundingMode.HALF_UP
import java.time.*
import java.util.UUID

fun uid() = UUID.randomUUID().toString()
fun today() = LocalDate.now().toString()
val types = listOf("Expense","Income","Transfer","Refund","Adjustment")
val groups = listOf("Cash","Bank","Credit card","Debit card","Savings","Investment","Loan","Insurance")
data class Account(val name:String="",val group:String="Cash",val opening:Long=0,
    val hidden:Boolean=false,val exclude:Boolean=false,val payer:String="",val closing:Int=1,
    val due:Int=15,val since:String=today())
data class Category(val name:String="",val icon:String="•",val hidden:Boolean=false)
fun String.categoryKey()=split(" › ").joinToString(" › "){part->
    part.key().ifEmpty{part.trim()}
}
val defaultCategories = listOf(
    Category("Food","🍲"),
    Category("Groceries","🛒"),
    Category("Fuel","⛽"),
    Category("Transport","🚆"),
    Category("Vehicle","🚗"),
    Category("Health","🩺"),
    Category("Donations","🤝"),
    Category("Shopping","🛍"),
    Category("Bills","💡"),
    Category("Mobile & Internet","📱"),
    Category("Home","🏠"),
    Category("Electronics","💻"),
    Category("Personal Care","🧴"),
    Category("Sports & Fitness","🏸"),
    Category("Entertainment","🎬"),
    Category("Gifts","🎁"),
    Category("Education","📚"),
    Category("Business","💼"),
    Category("Investments","📈"),
    Category("Repayments","💳"),
    Category("Fees & Taxes","🧾"),
    Category("Subscriptions","🔁"),
    Category("Salary","💰"),
    Category("Cashback & Rewards","🪙"),
    Category("Allowance","💵"),
    Category("Other","•")
)
@androidx.room.Entity
data class Tx(@androidx.room.PrimaryKey val id:String=uid(),val date:String=today(),val type:String="Expense",
    val account:String="Cash",val category:String="Food",val to:String="",val amount:Long=0,
    val fee:Long=0,val note:String="",val tags:String="",val receipt:String="",val photoName:String="",
    val currency:String="INR",val rate:String="1",val original:String="",val time:String=LocalTime.now().withNano(0).withSecond(0).toString())
data class Rule(val item:Tx=Tx(),val interval:String="Monthly",val count:Int=0,val next:Int=0,val split:Boolean=false)
data class Settings(
    val accounts:List<Account> = listOf(Account("Cash"),Account("Bank","Bank")),
    val cats:List<Category> = defaultCategories,
    val budgets:Map<String,Long> = emptyMap(),val rules:List<Rule> = emptyList(),
    val templates:List<Tx> = emptyList(),val memos:Map<String,String> = emptyMap(),
    val rates:Map<String,String> = mapOf("INR" to "1"),val seen:Set<String> = emptySet(),
    val month:Int=1,val week:Int=1,val carry:Boolean=false,val dark:String="System",
    val start:String="Daily",val widget:String="Pastel",val accent:String="Pastel",val reminder:Boolean=false,val decimals:Boolean=true)
data class Book(val s:Settings=Settings(),val rows:List<Tx> = emptyList()){
    // Derived once per immutable snapshot. Exclude the index from portable backups.
    @Transient @Volatile private var cached:Timeline?=null
    val timeline:Timeline get()=cached ?: synchronized(this){
        cached ?: Timeline(rows).also{cached=it}
    }
    fun prepare(previous:Book){
        if(previous.rows===rows)cached=previous.timeline
        else timeline
    }
}

class Timeline(rows:List<Tx>){
    val sorted=rows.sortedWith(compareByDescending<Tx>{it.date}.thenByDescending{it.time})
    private val cumulative=LongArray(sorted.size+1)
    init {
        for(i in sorted.indices.reversed()){
            val t=sorted[i]
            cumulative[i]=cumulative[i+1]+t.income()-t.spent()
        }
    }
    private fun before(date:String):Int {
        var start=0
        var end=sorted.size
        while(start<end){
            val mid=(start+end) ushr 1
            if(sorted[mid].date>=date)start=mid+1 else end=mid
        }
        return start
    }
    fun window(start:String,end:String):List<Tx> =
        if(start>=end)emptyList() else sorted.subList(before(end),before(start))
    fun carry(start:String)=cumulative[before(start)]
}

// Fast Indian-grouped currency text. No NumberFormat allocation on the hot path.
fun money(n:Long,decimals:Boolean=true):String {
    val neg=n<0
    val abs=if(neg)-n else n
    val whole=(abs/100).toString()
    val frac=(abs%100).toInt()
    val out=StringBuilder(whole.length+whole.length/2+10)
    if(neg)out.append('−')
    out.append('₹')
    if(whole.length<=3)out.append(whole)
    else {
        val first=whole.length-3
        val head=first%2
        var i=0
        if(head>0){out.append(whole,0,head);i=head}
        while(i<first){
            if(i>0)out.append(',')
            out.append(whole,i,i+2);i+=2
        }
        out.append(',').append(whole,first,whole.length)
    }
    if(decimals){
        out.append('.')
        if(frac<10)out.append('0')
        out.append(frac)
    }
    return out.toString()
}
fun raw(n:Long)=BigDecimal.valueOf(n,2).toPlainString()
fun calc(text:String):BigDecimal {
    val input=text.trim().replace("×","*").replace("÷","/")
    require(input.length in 1..80)
    var i=0
    fun number():BigDecimal {
        val start=i
        if(input.getOrNull(i)=='-') i++
        while(i<input.length && (input[i].isDigit()||input[i]=='.')) i++
        return input.substring(start,i).toBigDecimal()
    }
    fun term():BigDecimal {
        var v=number()
        while(i<input.length && input[i] in "*/") v=if(input[i++]=='*') v*number() else v.divide(number(),16,HALF_UP)
        return v
    }
    var v=term()
    while(i<input.length) v=when(input[i++]){'+'->v+term(); '-'->v-term(); else->error("Invalid amount")}
    return v
}
fun minor(v:String,rate:String="1")=(calc(v)*rate.toBigDecimal()).movePointRight(2).setScale(0,HALF_UP).longValueExact()
data class Posting(val name:String,val value:Long,val system:Boolean=false)
fun Tx.debit()=when(type){"Income","Refund","Adjustment"->amount;else-> -amount}
fun Tx.postings():List<Posting> {
    val debit=debit()
    return buildList {
        add(Posting(account,debit))
        if(type=="Transfer") add(Posting(to,-debit)) else
            add(Posting(when(type){"Income"->"Income";"Adjustment"->"Equity";else->"Expense"},-debit,true))
        if(fee!=0L) { add(Posting(account,-fee));add(Posting("Expense",fee,true)) }
    }
}
private fun Tx.checkFields(s:Settings,names:Set<String>) {
    LocalDate.parse(date); LocalTime.parse(time)
    require(type in types && amount in -99999999999999..99999999999999 && (amount>0 || type=="Adjustment"&&amount!=0L)) {"Check the amount"}
    require(account in names) {"Choose an account"}
    require(type!="Transfer" || account!=to && to in names) {"Choose a different destination"}
    require(fee in 0..99999999999999 && (fee==0L||type=="Transfer"))
    require(category.isNotBlank() || type in listOf("Transfer","Adjustment"))
    require(rate.toBigDecimal().signum()>0 && (currency!="INR"||rate.toBigDecimal().compareTo(BigDecimal.ONE)==0))
    require(original.isEmpty() && currency=="INR" || original.isNotEmpty() && minor(original,rate)==amount)
    require(receipt.isEmpty() || receipt.matches(Regex("[a-f0-9-]{36}")))
    require(date.length==10 && date.take(4).toInt() in 1..9999)
    require(id.isNotBlank())
}
fun Tx.check(s:Settings) = checkFields(s, s.accounts.mapTo(HashSet(s.accounts.size)){it.name})
fun Tx.income()=if(type=="Income") amount else 0L
fun Tx.spent()=when(type){"Expense"->amount;"Refund"-> -amount;else->fee}
fun Tx.change(name:String):Long {
    val d=debit()
    var v=0L
    if(account==name)v+=d
    if(type=="Transfer"&&to==name)v-=d
    if(fee!=0L&&account==name)v-=fee
    return v
}
fun Book.balances():Map<String,Long> {
    val m=LinkedHashMap<String,Long>(s.accounts.size*2)
    for(a in s.accounts)m[a.name]=a.opening
    for(t in rows){
        val d=t.debit()
        val a=t.account
        var v=m.getValue(a)
        v=Math.addExact(v,d)
        if(t.fee!=0L)v=Math.addExact(v,-t.fee)
        m[a]=v
        if(t.type=="Transfer"){
            val to=t.to
            m[to]=Math.addExact(m.getValue(to),-d)
        }
    }
    return m
}
private fun Settings.checkBase(){
    require(accounts.isNotEmpty() && accounts.map{it.name}.distinct().size==accounts.size)
    require(accounts.all{it.opening in -99999999999999..99999999999999 && it.name.isNotBlank() && it.closing in 1..31 && it.due in 1..31 && (it.payer.isEmpty()||accounts.any{a->a.name==it.payer&&a.name!=it.name})})
    require(month in 1..28 && week in 1..7)
}
private fun Settings.checkExtras(names:Set<String>){
    templates.forEach{it.checkFields(this,names)}
    rules.forEach{it.item.checkFields(this,names);require(it.next>=0&&it.count>=0&&(!it.split||it.count>=2))}
}
fun Settings.validateSettings(){
    checkBase()
    checkExtras(accounts.mapTo(HashSet(accounts.size)){it.name})
}
fun Book.validate(){
    s.checkBase()
    val names=s.accounts.mapTo(HashSet(s.accounts.size)){it.name}
    val ids=HashSet<String>(rows.size*2)
    for(t in rows){require(ids.add(t.id));t.checkFields(s,names)}
    s.checkExtras(names)
    balances()
}
// Fast path for edits: settings rules/templates are small, so only changed rows are checked.
fun Book.validateDelta(original:Map<String,Tx>){
    s.checkBase()
    val names=s.accounts.mapTo(HashSet(s.accounts.size)){it.name}
    val ids=HashSet<String>(rows.size*2)
    for(t in rows){
        require(ids.add(t.id))
        if(original[t.id]!=t)t.checkFields(s,names)
    }
    s.checkExtras(names)
    balances()
}
fun period(d:LocalDate,start:Int)=YearMonth.from(if(d.dayOfMonth<start)d.minusMonths(1) else d)
fun Rule.date(i:Int):LocalDate {
    val d=LocalDate.parse(item.date); val n=i.toLong()
    return when(interval) {"Daily"->d.plusDays(n);"Weekly"->d.plusWeeks(n);"Yearly"->d.plusYears(n);else->d.plusMonths(n)}
}
fun Rule.entry(i:Int):Tx {
    val amount=if(split) item.amount/count + (if(i<item.amount%count)1 else 0) else item.amount
    return item.copy(id=item.id+"-"+i,date=date(i).toString(),amount=amount,
        original=if(split) "" else item.original,note=if(split) "${item.note} · ${i+1}/$count" else item.note)
}
fun YearMonth.on(day:Int)=atDay(minOf(day,lengthOfMonth()))
fun Book.advance(now:LocalDate=LocalDate.now()):Book {
    if(s.rules.isEmpty() && s.accounts.none{it.payer.isNotEmpty()})return this
    val ids=rows.mapTo(hashSetOf()){it.id}
    val added=mutableListOf<Tx>()
    var rulesChanged=false
    val rules=if(s.rules.isEmpty())s.rules else s.rules.mapNotNull{rule->
        var i=rule.next
        while((rule.count==0||i<rule.count)&&rule.date(i)<=now){
            val t=rule.entry(i++)
            if(ids.add(t.id)) added.add(t)
        }
        val next=if(rule.count!=0&&i>=rule.count)null else if(i==rule.next)rule else rule.copy(next=i)
        if(next!=rule)rulesChanged=true
        next
    }
    val seen=s.seen.toMutableSet()
    val seenBefore=s.seen.size
    val extra=mutableListOf<Tx>()
    for(card in s.accounts){
        if(card.payer.isEmpty())continue
        var m=YearMonth.parse(card.since.take(7))
        while(m.on(card.due)<=now){
            val date=m.on(card.due)
            val key="card:${card.name}:$m"
            if(date.toString()>=card.since && seen.add(key)){
                val cutoff=(if(card.due<=card.closing)m.minusMonths(1) else m).on(card.closing).toString()
                val debt= -card.opening-(rows+added+extra).filter{it.date<=cutoff || it.date<=date.toString()&&it.type=="Transfer"&&it.to==card.name}.sumOf{it.change(card.name)}
                if(debt>0 && ids.add(key)) extra+=Tx(id=key,date=date.toString(),type="Transfer",account=card.payer,to=card.name,amount=debt,note="Card settlement",category="")
            }
            m=m.plusMonths(1)
        }
    }
    if(added.isEmpty() && extra.isEmpty() && !rulesChanged && seen.size==seenBefore)return this
    return copy(s=s.copy(rules=rules,seen=seen),rows=added+extra+rows)
}
// Period key from an ISO date string without parsing a LocalDate.
fun periodKey(date:String,start:Int):YearMonth {
    var y=date.substring(0,4).toInt()
    var m=date.substring(5,7).toInt()
    if(date.substring(8,10).toInt()<start){m--;if(m==0){m=12;y--}}
    return YearMonth.of(y,m)
}
// The same filters apply to the visible period and each month in Insights.
data class JournalFilter(
    val account:String="All accounts", val kind:String="All types", val query:String=""
){
    fun matches(t:Tx):Boolean =
        (account=="All accounts" || account==t.account || account==t.to) &&
        (kind=="All types" || kind==t.type) &&
        (query.isBlank() || "${t.note} ${t.tags} ${t.category} ${t.account} ${t.to} ${raw(t.amount)}".contains(query,true))
}

fun Tx.chartCategory()=if(fee>0)"Fees" else category

fun List<Tx>.insightTransactions(category:String?,income:Boolean):List<Tx> {
    if(category==null)return emptyList()
    return filter { t ->
        t.chartCategory()==category && (if(income)t.income() else t.spent())!=0L
    }
}

// Assign palette positions before narrowing the pie to one category.
data class Slice(val name:String,val amount:Long,val colorIndex:Int)

fun List<Tx>.pieSlices(income:Boolean):List<Slice> =
    groupingBy{it.chartCategory()}
        .fold(0L){total,t-> total + if(income)t.income() else t.spent()}
        .filterValues{it>0}.entries.sortedByDescending{it.value}
        .mapIndexed{i,entry-> Slice(entry.key,entry.value,i)}

fun Timeline.sixMonthTrend(
    end:YearMonth, startDay:Int, income:Boolean, category:String?, filter:JournalFilter
):List<Pair<String,Long>> = (5 downTo 0).map { offset ->
    val month=end.minusMonths(offset.toLong())
    val rows=window(month.atDay(startDay).toString(),month.plusMonths(1).atDay(startDay).toString())
    val total=rows.sumOf { t ->
        when {
            category!=null && t.chartCategory()!=category -> 0L
            !filter.matches(t) -> 0L
            income -> t.income()
            else -> t.spent()
        }
    }
    month.month.name.take(3) to total
}

// Preserve incomplete expressions while typing. Reject ambiguous pasted amounts as a whole.
internal fun normaliseEntryAmount(input:String):String? {
    val value=input.trim().replace('−','-').replace('٫','.')
    if(value.length>80 || value.any{!it.isDigit() && it !in ".+-*/×÷,"})return null
    if(',' !in value)return value
    if(!value.matches(Regex("-?[0-9]+,[0-9]{0,2}")))return null
    return value.replace(',','.')
}
