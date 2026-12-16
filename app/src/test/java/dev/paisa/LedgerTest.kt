package dev.paisa

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LedgerTest {
    val card=Account("Visa","Credit card",payer="Bank",closing=31,due=15,since="2026-01-01")
    val s=Settings(accounts=Settings().accounts+card)
    val sample=listOf(
        Tx(account="Bank",type="Income",amount=5000000),
        Tx(account="Bank",amount=25000),
        Tx(account="Bank",type="Transfer",to="Cash",amount=500000,fee=1000),
        Tx(account="Visa",amount=200000),
        Tx(account="Bank",type="Transfer",to="Visa",amount=200000)
    )
    @Test fun example(){
        val b=Book(s,sample)
        b.validate()
        assertTrue(sample.all{it.postings().sumOf{p->p.value}==0L})
        assertEquals(mapOf("Bank" to 4274000L,"Cash" to 500000L,"Visa" to 0L),b.balances())
        assertEquals(226000L,b.rows.sumOf{it.spent()})
    }
    @Test fun refundsEditsDeletes(){
        val t=Tx(amount=1234)
        val r=t.copy(id=uid(),type="Refund")
        assertEquals(0L,Book(rows=listOf(t,r)).balances()["Cash"])
        assertEquals(666L,Book(rows=listOf(t.copy(amount=568),r)).balances()["Cash"])
        assertEquals(1234L,Book(rows=listOf(r)).balances()["Cash"])
    }
    @Test fun calcAndCurrencies(){
        assertEquals(700L,minor("1+3×4÷2"))
        assertEquals(8346L,minor("1","83.455"))
        assertEquals(-500L,minor("-10+5"))
        assertThrows(ArithmeticException::class.java){minor("1/0")}
        assertThrows(IllegalArgumentException::class.java){Tx(type="Transfer",amount=100,to="Cash").check(s)}
    }
    @Test fun monthEnd(){
        val rule=Rule(Tx(date="2024-01-31",amount=1000),count=3,split=true)
        val feb=Book(s.copy(rules=listOf(rule))).advance(LocalDate.parse("2024-02-29"))
        assertEquals(listOf("2024-01-31","2024-02-29"),feb.rows.map{it.date})
        val mar=feb.advance(LocalDate.parse("2024-03-31"))
        assertEquals(1000L,mar.rows.sumOf{it.amount})
        assertEquals(mar,mar.advance(LocalDate.parse("2024-03-31")))
        assertTrue(mar.s.rules.isEmpty())
    }
    @Test fun cardSettlement(){
        val items=listOf(Tx(account="Visa",date="2026-01-20",amount=10000),Tx(account="Visa",date="2026-02-01",amount=3000),
            Tx(type="Transfer",account="Bank",to="Visa",amount=4000,date="2026-02-05"))
        val date=LocalDate.parse("2026-02-15")
        val b=Book(s,items).advance(date)
        assertEquals(-3000L,b.balances()["Visa"])
        assertEquals(6000L,b.rows.first().amount)
        assertEquals(b,b.advance(date))
        assertEquals(13000L,b.rows.sumOf{it.spent()})
    }
    @Test fun csvRoundTrip(){
        val b=Book(s,sample.map{it.copy(note="café, \"tea\"\nfood")})
        val p=stage(Book(),csvRows(b.csv()))
        assertEquals(emptyList<String>(),p.issues)
        assertEquals(b.balances(),p.result.balances())
        assertEquals(b.rows.first().note,p.result.rows.first().note)
        assertEquals(5,stage(p.result,csvRows(b.csv())).duplicates)
        assertEquals(5,stage(b,csvRows(b.csv())).duplicates)
    }
    @Test fun sqliteAliasesAndSkippedRows(){
        val r=mapOf("uid" to "44","wdate" to "1720000000000","assetuid" to "8","amount" to "12.10","dotype" to "1")
        val base=Book()
        val p=stage(base,sequenceOf(r,r,r+("dotype" to "9"),r+("isdel" to "1")),mapOf("8" to "Bank"),sqlite=true)
        assertEquals(1,p.result.rows.size)
        assertEquals(-1210L,p.result.balances()["Bank"])
        assertEquals(1,p.issues.size)
        assertEquals(1,p.duplicates)
        assertTrue(base.rows.isEmpty())
    }
    @Test fun scale(){
        val b=Book(rows=List(100000){Tx(id=it.toString(),amount=101,time="12:00",date="2026-11-11")})
        b.validate()
        assertEquals(-10100000L,b.balances()["Cash"])
    }
}
