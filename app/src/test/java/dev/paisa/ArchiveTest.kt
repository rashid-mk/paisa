package dev.paisa
import java.io.*
import org.junit.Assert.*
import org.junit.Test

class ArchiveTest{
    @Test fun recoveryAndDamage(){
        val bytes=random(700000)
        val stream=ByteArrayOutputStream()
        val pass="sample-long-password"
        seal(pass,stream){it.write(bytes)}
        val encrypted=stream.toByteArray()
        fun decrypt(b:ByteArray,p:String=pass)=ByteArrayOutputStream().apply{unseal(b.inputStream(),p,this)}.toByteArray()
        assertArrayEquals(bytes,decrypt(encrypted))
        assertThrows(Exception::class.java){decrypt(encrypted,"wrong password")}
        assertThrows(Exception::class.java){decrypt(encrypted.copyOf(262188))}
        encrypted[737]=0
        encrypted[738]=(encrypted[738].toInt() xor 1).toByte()
        assertThrows(Exception::class.java){decrypt(encrypted)}
    }
}

class ExcelTest{
    @Test fun workbookRoundTrip(){
        val b=Book(rows=listOf(Tx(note="A&B <> 🛒",amount=24050,account="Cash"),Tx(type="Transfer",account="Cash",to="Bank",amount=300,fee=12)))
        val f=File.createTempFile("demo",".xlsx")
        try{
            b.xlsx(f.outputStream())
            val p=stage(Book(),excelRows(f).asSequence())
            assertEquals(b.balances(),p.result.balances())
            assertEquals(b.rows.first().note,p.result.rows.first().note)
            assertTrue(p.issues.isEmpty())
        }finally{f.delete()}
    }
}
