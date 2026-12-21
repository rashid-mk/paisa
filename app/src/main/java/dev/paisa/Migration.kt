package dev.paisa
import android.database.sqlite.SQLiteDatabase
import java.time.*
import java.io.*
import java.util.zip.ZipInputStream
import java.security.MessageDigest

fun String.key()=lowercase().filter{it.isLetterOrDigit()}
typealias Fields=Map<String,String>
fun Fields.col(vararg names:String)=names.firstNotNullOfOrNull{get(it.key())?.trim()?.takeIf(String::isNotEmpty)}?:""
private fun escapeCsvValue(s:String)=if(s.firstOrNull() in listOf('=','+','-','@','\t','\r')&&s.toBigDecimalOrNull()==null)"'$s" else s
fun csvCell(s:String):String {
    val escaped=escapeCsvValue(s)
    return "\""+escaped.replace("\"","\"\"")+"\""
}
private fun Tx.csvValues()=listOf(id,date,time,type,account,category,to,raw(amount),raw(fee),note,tags,currency,rate,original)
private const val csvHeader="ID,Date,Time,Type,Account,Category,To,Amount,Fee,Note,Tags,Currency,Rate,Original"
fun Book.csv()=buildString{
    append("\uFEFF$csvHeader\r\n")
    rows.forEach{t->
        append(t.csvValues().joinToString(",",transform=::csvCell))
        append("\r\n")
    }
}
fun csvRows(text:String):Sequence<Fields> = sequence{
    val src=text.removePrefix("\uFEFF").replace("\r\n","\n").trimEnd()+"\n"
    val sep=if(src.substringBefore('\n').contains('\t'))'\t' else ','
    val cell=StringBuilder()
    val line=mutableListOf<String>()
    var names=listOf<String>()
    var quoted=false
    var i=0
    while(i<src.length){
        val c=src[i++]
        if(c=='"'){
            if(quoted&&src.getOrNull(i)=='"'){cell.append('"');i++}else quoted=!quoted
        }else if(!quoted&&(c==sep||c=='\n')){
            line.add(cell.toString());cell.clear()
            if(c=='\n'){
                if(names.isEmpty())names=line.map{it.key()}
                else if(line.any{it.isNotBlank()})yield(names.zip(line).toMap())
                line.clear()
            }
        }else cell.append(c)
    }
    require(!quoted&&"date" in names){"Expected a UTF-8 CSV with a Date column"}
}
data class Preview(val base:Book,val result:Book,val issues:List<String>,val duplicates:Int,val info:String,val restore:Boolean=false,
    val categoryChanges:Map<Pair<String,String>,Int>?=null)

// Explicit opt-in only. Normal imports must still ignore existing transaction IDs.
fun previewCategories(b:Book,text:String,organize:Boolean=false):Preview {
    val keys=csvHeader.split(',').map{it.key()}
    require(text.removePrefix("\uFEFF").substringBefore('\n').trimEnd()==csvHeader){"Choose a Paisa CSV export."}
    val known=b.s.cats.mapTo(hashSetOf()){it.name}
    if(organize)known.addAll(defaultCategories.map{it.name})
    val byId=b.rows.associateBy{it.id}
    val updates=mutableMapOf<String,Tx>()
    val seen=hashSetOf<String>()
    val counts=linkedMapOf<Pair<String,String>,Int>()
    csvRows(text).forEachIndexed{i,row->
        val id=row["id"].orEmpty()
        val tx=byId[id]
        require(tx!=null && seen.add(id)){"Row ${i+2} has an unknown or repeated ID. Nothing changed."}
        val category=row["category"]?:error("Missing category on row ${i+2}.")
        val proposed=tx.copy(category=category)
        val exported=proposed.csvValues()
        require(keys.indices.all{j->row[keys[j]]==escapeCsvValue(exported[j]).replace("\r\n","\n")}){
            "Row ${i+2} differs from your current entry. Only categories can change."
        }
        if(category!=tx.category){
            require(tx.type!="Transfer" && category.isNotBlank() && category in known){
                "Check the category on row ${i+2}. Use an existing category and leave transfers unchanged."
            }
            updates[id]=proposed
            val pair=tx.category to category
            counts[pair]=counts.getOrDefault(pair,0)+1
        }
    }
    require(updates.isNotEmpty()){"No category changes found."}
    val rows=b.rows.map{updates[it.id]?:it}
    val settings=if(organize) b.s.organizedCategories(rows,counts.keys.map{it.first}.toSet()) else b.s
    val result=b.copy(s=settings,rows=rows)
    val added=settings.cats.map{it.name}-b.s.cats.map{it.name}.toSet()
    val removed=b.s.cats.map{it.name}-settings.cats.map{it.name}.toSet()
    val details=buildString{
        if(added.isNotEmpty())append("\nAdd • "+added.joinToString())
        if(removed.isNotEmpty())append("\nRemove unused • "+removed.joinToString())
    }
    result.validateDelta(byId)
    return Preview(b,result,emptyList(),0,
        "Change categories on ${updates.size} entries. No entries will be added or deleted. Budgets and schedules stay unchanged.$details",
        categoryChanges=counts)
}
// Only retire superseded labels after the last reference has moved.
private fun Settings.organizedCategories(rows:List<Tx>,replaced:Set<String>):Settings {
    val used=rows.mapTo(hashSetOf()){it.category}
    val referenced=buildSet{
        addAll(used)
        templates.forEach{add(it.category)}
        rules.forEach{add(it.item.category)}
        budgets.keys.forEach{add(it.substringAfter('|'))}
        cats.forEach{add(it.name.substringBefore(" › ",""))}
    }
    val activeKeys=defaultCategories.filter{it.name in used}.mapTo(hashSetOf()){it.name.categoryKey()}
    val keep=cats.filterNot{
        it.name !in referenced && (it.name in replaced || it.name.categoryKey() in activeKeys)
    }
        .distinctBy{it.name}
    val existing=keep.mapTo(hashSetOf()){it.name}
    val additions=defaultCategories.filter{it.name in used && it.name !in existing}
    return copy(cats=keep+additions)
}

fun stage(b:Book,records:Sequence<Fields>,accounts:Fields=emptyMap(),cats:Fields=emptyMap(),sqlite:Boolean=false):Preview{
    val names=b.s.accounts.mapTo(linkedSetOf()){it.name}
    names.addAll(accounts.values.filter{it.isNotBlank()})
    val categories=b.s.cats.mapTo(linkedSetOf()){it.name}
    val issues=mutableListOf<String>()
    val ids=b.rows.mapTo(hashSetOf()){it.id}
    val matches=mutableMapOf<String,Int>()
    val new=mutableListOf<Tx>()
    val transfers=hashSetOf<String>()
    var duplicates=0
    var deleted=0
    records.forEachIndexed{i,r->
        if(r.col("isdel","cisdel","zisdel") in listOf("1","true")){deleted++;return@forEachIndexed}
        val ref=r.col("uid","cuid","id","zuid").ifEmpty{(i+2).toString()}
        try{
            val rawDate=r.col("wdate","date","zdate")
            val epoch=rawDate.toLongOrNull()
            val d=if(epoch==null)LocalDate.parse(rawDate.take(10)) else
                Instant.ofEpochMilli(if(epoch<100000000000L)epoch*1000 else epoch).atZone(ZoneId.systemDefault()).toLocalDate()
            val type=when(val v=r.col("dotype","type","incomeexpense").lowercase()){
                "0","income"->"Income";"1","expense"->"Expense";"2","3","4","transfer","transferout"->"Transfer"
                "refund"->"Refund";"adjustment"->"Adjustment";else->error("Unknown type $v")
            }
            val name=r.col("account","asset").ifBlank{accounts[r.col("assetuid","assets","accountid")].orEmpty()}
            require(name.isNotBlank()){"Unknown account"}
            val target=if(type=="Transfer")r.col("to","destination").ifBlank{accounts[r.col("toassetuid","toassetid")].orEmpty()} else ""
            require(type!="Transfer"||target.isNotEmpty()&&target!=name){"Unresolved transfer"}
            val category=r.col("category","categoryname","ctgname").ifBlank{cats[r.col("ctguid","categoryid","categoryuid")].orEmpty()}.ifBlank{"Other"}
            val sub=r.col("subcategory")
            val cat=if(type=="Transfer")"" else if(sub=="")category else "$category › $sub"
            val currency=r.col("currency","iso").ifEmpty{"INR"}
            val rate=r.col("rate").ifEmpty{"1"}
            val amount=minor(r.col("amount","money","zmoney","inr").replace(",",""))
            require(currency=="INR"||r.col("original").isNotEmpty()){"Missing FX amounts"}
            val t=Tx(id="",date=d.toString(),time=r.col("time").ifBlank{"00:00"},type=type,account=name,category=cat,to=target,
                amount=amount,fee=minor(r.col("fee").ifBlank{"0"}),note=r.col("note","content","memo","zcontent"),
                photoName=r.col("photo","photoname","filename","imagepath").substringAfterLast('/'),tags=r.col("tags"),currency=currency,rate=rate,original=r.col("original"))
            LocalTime.parse(t.time)
            require((amount>0||type=="Adjustment"&&amount!=0L)&&t.fee>=0 && (t.fee==0L||type=="Transfer")){"Check amount or fee"}
            require(amount in -99999999999999..99999999999999 && t.fee in 0..99999999999999){"Amount out of range"}
            require(rate.toBigDecimal().signum()>0 && (currency!="INR"||rate.toBigDecimal().compareTo(java.math.BigDecimal.ONE)==0)){"Check the rate"}
            require(t.original=="" || minor(t.original,rate)==amount){"Check the converted amount"}
            if(type=="Transfer"&&sqlite)require(transfers.add("$rawDate:$name:$target:$amount")){"Possible duplicate transfer"}
            val hash=MessageDigest.getInstance("SHA-256").digest(json.toJson(t).toByteArray()).joinToString(""){(it.toInt() and 255).toString(16).padStart(2,'0')}
            val n=matches.getOrDefault(hash,0)+1;matches[hash]=n
            val id=if(sqlite&&r.col("uid","cuid","id")!="")"realbyte:$ref" else "csv:$hash:$n"
            if(!ids.add(id)||id in b.s.seen||r.col("id") in ids){duplicates++;return@forEachIndexed}
            names.add(name);if(target!="")names.add(target)
            if(cat!="")categories.add(cat)
            new+=t.copy(id=id)
        }catch(e:Exception){issues+="Row $ref · "+(e.message?:"Unknown row format")}
    }
    val settings=b.s.copy(accounts=b.s.accounts+(names-b.s.accounts.map{it.name}.toSet()).map{Account(it,"Imported")},
        cats=b.s.cats+(categories-b.s.cats.map{it.name}.toSet()).map{Category(it)},seen=b.s.seen+new.map{it.id})
    val result=Book(settings,b.rows+new)
    result.validate()
    return Preview(b,result,issues,duplicates,"${new.size} new · $deleted deleted source rows ignored. New accounts start at zero. Verify dates, rates, amounts and opening balances. Schedules, photos, settings and budgets require separate setup.")
}
private fun SQLiteDatabase.readTable(vararg candidates:String):Sequence<Fields> = sequence{
    val name=candidates.firstOrNull{n->rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND upper(name)=?",arrayOf(n)).use{it.moveToFirst()}}?:return@sequence
    rawQuery("SELECT * FROM $name",null).use{c->
        val names=c.columnNames.map{it.key()}
        while(c.moveToNext()){
            yield(names.indices.filter{c.getType(it)!=4}.associate{names[it] to (c.getString(it)?:"")})
        }
    }
}
fun Paisa.migrate(b:Book,input:InputStream):Preview{
    val f=File.createTempFile("source",".sqlite",cacheDir)
    try{
        val stream=input.buffered()
        stream.mark(20)
        val magic=ByteArray(16);stream.read(magic);stream.reset()
        val head=String(magic)
        if(head.startsWith("PK")){
            f.outputStream().use{stream.copyTo(it)}
            if(java.util.zip.ZipFile(f).use{it.getEntry("xl/workbook.xml")!=null})return stage(b,excelRows(f).asSequence())
            val dbBytes=ZipInputStream(f.inputStream()).use{z->
                var bytes:ByteArray?=null
                while(true){
                    val entry=z.nextEntry?:error("No SQLite or XLSX workbook found")
                    if(entry.name.lowercase().endsWith(".sqlite")||entry.name.endsWith(".db")){
                        bytes=z.limited(64*1024*1024);break
                    }
                }
                requireNotNull(bytes)
            }
            f.writeBytes(dbBytes)
        }else if(head.startsWith("SQLite format"))f.outputStream().use{stream.copyTo(it)}
        else return stage(b,csvRows(String(stream.limited(32*1024*1024))))
        SQLiteDatabase.openDatabase(f.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use{db->
            fun lookup(vararg tables:String)=db.readTable(*tables).associate{it.col("uid","id","cuid","zuid") to it.col("nicname","name","title","zname")}.filterKeys{it!=""}
            val assets=lookup("ASSETS","ASSET","ZASSETS")
            val cats=lookup("CATEGORY","ZCATEGORY")
            val rows=db.readTable("INOUTCOME","ZINOUTCOME")
            require(rows.any()){"Unknown or empty database. Try CSV."}
            return stage(b,rows,assets,cats,true)
        }
    }finally{f.delete()}
}
