package dev.paisa
import java.io.*
import java.time.LocalDate
import java.util.zip.*
import org.xml.sax.*
import org.xml.sax.helpers.DefaultHandler
import javax.xml.parsers.SAXParserFactory

private val columns=listOf("ID","Date","Time","Type","Account","Category","To","Amount","Fee","Note","Tags","Currency","Rate","Original")
fun Book.xlsx(out:OutputStream){
    val ns="http://schemas.openxmlformats.org"
    val office="$ns/officeDocument/2006/relationships"
    val sheet="$ns/spreadsheetml/2006/main"
    val content="application/vnd.openxmlformats-officedocument.spreadsheetml"
    ZipOutputStream(out).use{zip->
        fun file(path:String,text:String){
            zip.putNextEntry(ZipEntry(path))
            zip.write(text.toByteArray());zip.closeEntry()
        }
        file("[Content_Types].xml","""<Types xmlns="$ns/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="$content.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="$content.worksheet+xml"/></Types>""")
        file("_rels/.rels","""<Relationships xmlns="$ns/package/2006/relationships"><Relationship Id="rId1" Type="$office/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
        file("xl/workbook.xml","""<workbook xmlns="$sheet" xmlns:r="$office"><sheets><sheet name="Transactions" sheetId="1" r:id="rId1"/></sheets></workbook>""")
        file("xl/_rels/workbook.xml.rels","""<Relationships xmlns="$ns/package/2006/relationships"><Relationship Id="rId1" Type="$office/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""")
        zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
        val writer=zip.bufferedWriter()
        writer.write("""<worksheet xmlns="$sheet"><sheetData>""")
        fun row(n:Int,v:List<String>){
            writer.write("""<row r="$n">""")
            v.forEachIndexed{i,x->
                val pos=("${'A'+i}$n")
                if(n>1 && i in 7..8)writer.write("""<c r="$pos"><v>$x</v></c>""")
                else {
                    val text=x.filter{it>=' '||it=='\n'||it=='\t'}.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                    writer.write("""<c r="$pos" t="inlineStr"><is><t xml:space="preserve">$text</t></is></c>""")
                }
            }
            writer.write("</row>")
        }
        row(1,columns)
        rows.forEachIndexed{i,t->row(i+2,listOf(t.id,t.date,t.time,t.type,t.account,t.category,t.to,raw(t.amount),raw(t.fee),t.note,t.tags,t.currency,t.rate,t.original))}
        writer.write("</sheetData></worksheet>");writer.flush();zip.closeEntry()
    }
}
fun excelRows(file:File):List<Fields>{
    val shared=mutableListOf<String>()
    val records=mutableListOf<Fields>()
    val keys=mutableMapOf<String,String>()
    ZipFile(file).use{z->
        fun parse(path:String,strings:Boolean){
            val entry=z.getEntry(path)?:return
            require(entry.size in 0..80000000)
            val parser=SAXParserFactory.newInstance().newSAXParser()
            val handler=object:DefaultHandler(){
                var cell=""
                var kind=""
                var reading=false
                var value=StringBuilder()
                var fields=mutableMapOf<String,String>()
                override fun resolveEntity(publicId:String?,systemId:String?):InputSource=throw SAXException("External XML disabled")
                override fun startElement(uri:String?,local:String?,name:String,attrs:Attributes){
                    when(name){
                        "row"->fields=mutableMapOf()
                        "si"->value.clear()
                        "c"->{cell=attrs.getValue("r").takeWhile{it.isLetter()};kind=attrs.getValue("t")?:"";value.clear()}
                        "v","t"->reading=true
                    }
                }
                override fun characters(ch:CharArray,start:Int,length:Int){if(reading)value.append(ch,start,length)}
                override fun endElement(uri:String?,local:String?,name:String){
                    when(name){
                        "si"->shared.add(value.toString())
                        "v","t"->reading=false
                        "c"->fields[cell]=if(kind=="s")shared[value.toString().toInt()]else value.toString()
                        "row"->if(!strings){
                            if(keys.isEmpty()){
                                if(fields.values.any{it.key()=="date"})keys.putAll(fields.mapValues{it.value.key()})
                            }else if(fields.values.any{it.isNotBlank()}){
                                val row=fields.filterKeys{it in keys}.mapKeys{keys.getValue(it.key)}.toMutableMap()
                                row["date"]?.toDoubleOrNull()?.let{row["date"]=LocalDate.of(1899,12,30).plusDays(it.toLong()).toString()}
                                records.add(row)
                            }
                        }
                    }
                }
            }
            z.getInputStream(entry).use{input->
                val xml=input.bufferedReader().readText()
                require("<!DOCTYPE" !in xml)
                parser.parse(InputSource(StringReader(xml)),handler)
            }
        }
        parse("xl/sharedStrings.xml",true)
        parse("xl/worksheets/sheet1.xml",false)
    }
    require(keys.isNotEmpty()){"No Date heading on the first worksheet"}
    return records
}
