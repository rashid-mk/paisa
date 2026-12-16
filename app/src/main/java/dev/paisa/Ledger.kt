package dev.paisa
import java.math.BigDecimal
import java.math.RoundingMode.HALF_UP
import java.time.*
import java.util.UUID
import java.text.NumberFormat
import java.util.Locale

fun uid() = UUID.randomUUID().toString()
fun today() = LocalDate.now().toString()
val types = listOf("Expense","Income","Transfer","Refund","Adjustment")
val groups = listOf("Cash","Bank","Credit card","Debit card","Savings","Investment","Loan","Insurance")
data class Account(val name:String="",val group:String="Cash",val opening:Long=0,
    val hidden:Boolean=false,val exclude:Boolean=false,val payer:String="",val closing:Int=1,
    val due:Int=15,val since:String=today())
data class Category(val name:String="",val icon:String="•",val hidden:Boolean=false)
@androidx.room.Entity
data class Tx(@androidx.room.PrimaryKey val id:String=uid(),val date:String=today(),val type:String="Expense",
    val account:String="Cash",val category:String="Food",val to:String="",val amount:Long=0,
    val fee:Long=0,val note:String="",val tags:String="",val receipt:String="",val photoName:String="",
    val currency:String="INR",val rate:String="1",val original:String="",val time:String=LocalTime.now().withNano(0).withSecond(0).toString())
data class Rule(val item:Tx=Tx(),val interval:String="Monthly",val count:Int=0,val next:Int=0,val split:Boolean=false)
data class Settings(
    val accounts:List<Account> = listOf(Account("Cash"),Account("Bank","Bank")),
    val cats:List<Category> = listOf(Category("Food","🍲"),Category("Transport","🚆"),Category("Shopping","🛍"),Category("Bills","💡"),Category("Health","🩺"),Category("Home","🏠"),Category("Salary","💼"),Category("Other","•")),
    val budgets:Map<String,Long> = emptyMap(),val rules:List<Rule> = emptyList(),
    val templates:List<Tx> = emptyList(),val memos:Map<String,String> = emptyMap(),
    val rates:Map<String,String> = mapOf("INR" to "1"),val seen:Set<String> = emptySet(),
    val month:Int=1,val week:Int=1,val carry:Boolean=false,val dark:String="System",
    val start:String="Daily",val widget:String="Forest",val accent:String="Teal",val reminder:Boolean=false,val decimals:Boolean=true)
data class Book(val s:Settings=Settings(),val rows:List<Tx> = emptyList())

fun money(n:Long, decimals:Boolean=true):String {
    val fmt=NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"))
    fmt.minimumFractionDigits=if(decimals) 2 else 0
    fmt.maximumFractionDigits=if(decimals) 2 else 0
    return (if(n<0)"−" else "")+"₹"+fmt.format(BigDecimal.valueOf(n,2).abs())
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
fun Tx.postings():List<Posting> {
    val debit=when(type) {"Income","Refund","Adjustment"->amount;else-> -amount}
    return buildList {
        add(Posting(account,debit))
        if(type=="Transfer") add(Posting(to,-debit)) else
            add(Posting(when(type){"Income"->"Income";"Adjustment"->"Equity";else->"Expense"},-debit,true))
        if(fee!=0L) { add(Posting(account,-fee));add(Posting("Expense",fee,true)) }
    }
}
fun Tx.check(s:Settings) {
    LocalDate.parse(date); LocalTime.parse(time)
    require(type in types && amount in -99999999999999..99999999999999 && (amount>0 || type=="Adjustment"&&amount!=0L)) {"Check the amount"}
    require(s.accounts.any{it.name==account}) {"Choose an account"}
    require(type!="Transfer" || account!=to && s.accounts.any{it.name==to}) {"Choose a different destination"}
    require(fee in 0..99999999999999 && (fee==0L||type=="Transfer"))
    require(category.isNotBlank() || type in listOf("Transfer","Adjustment"))
    require(rate.toBigDecimal().signum()>0 && (currency!="INR"||rate.toBigDecimal().compareTo(BigDecimal.ONE)==0))
    require(original.isEmpty() && currency=="INR" || original.isNotEmpty() && minor(original,rate)==amount)
    require(receipt.isEmpty() || receipt.matches(Regex("[a-f0-9-]{36}")))
    require(date.length==10 && date.take(4).toInt() in 1..9999)
    require(id.isNotBlank() && postings().sumOf{it.value}==0L)
}
fun Tx.income()=if(type=="Income") amount else 0L
fun Tx.spent()=when(type){"Expense"->amount;"Refund"-> -amount;else->fee}
fun Tx.change(name:String)=postings().filter{!it.system&&it.name==name}.sumOf{it.value}
fun Book.balances():Map<String,Long> {
    val m=s.accounts.associate{it.name to it.opening}.toMutableMap()
    for(t in rows) for(p in t.postings()) if(!p.system) m[p.name]=Math.addExact(m.getValue(p.name),p.value)
    return m
}
fun Book.validate(){
    require(s.accounts.isNotEmpty() && s.accounts.map{it.name}.distinct().size==s.accounts.size)
    require(s.accounts.all{it.opening in -99999999999999..99999999999999})
    require(s.month in 1..28 && s.week in 1..7 && rows.distinctBy{it.id}.size==rows.size)
    s.accounts.forEach{a->require(a.name.isNotBlank()&&a.closing in 1..31&&a.due in 1..31 && (a.payer.isEmpty()||s.accounts.any{it.name==a.payer&&it.name!=a.name}))}
    rows.forEach{it.check(s)}
    s.templates.forEach{it.check(s)}
    s.rules.forEach{it.item.check(s);require(it.next>=0&&it.count>=0&&(!it.split||it.count>=2))}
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
    val ids=rows.mapTo(hashSetOf()){it.id}
    val added=mutableListOf<Tx>()
    val rules=s.rules.mapNotNull{rule->
        var i=rule.next
        while((rule.count==0||i<rule.count)&&rule.date(i)<=now){
            val t=rule.entry(i++)
            if(ids.add(t.id)) added.add(t)
        }
        if(rule.count!=0&&i>=rule.count)null else rule.copy(next=i)
    }
    val seen=s.seen.toMutableSet()
    for(card in s.accounts.filter{it.payer.isNotEmpty()}) {
        var m=YearMonth.parse(card.since.take(7))
        while(m.on(card.due)<=now){
            val date=m.on(card.due)
            val key="card:${card.name}:$m"
            if(date.toString()>=card.since && seen.add(key)){
                val cutoff=(if(card.due<=card.closing)m.minusMonths(1) else m).on(card.closing).toString()
                val debt= -card.opening-(rows+added).filter{it.date<=cutoff || it.date<=date.toString()&&it.type=="Transfer"&&it.to==card.name}.sumOf{it.change(card.name)}
                if(debt>0 && ids.add(key)) added+=Tx(id=key,date=date.toString(),type="Transfer",account=card.payer,to=card.name,amount=debt,note="Card settlement",category="")
            }
            m=m.plusMonths(1)
        }
    }
    return copy(s=s.copy(rules=rules,seen=seen),rows=added+rows)
}
