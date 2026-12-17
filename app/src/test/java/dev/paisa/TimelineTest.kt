package dev.paisa

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.system.measureNanoTime

class TimelineTest {
    @Test fun rangeAndCarry(){
        val transactions=listOf(
            Tx(date="2024-01-31",time="08:00",type="Income",amount=40000),
            Tx(date="2024-03-01",amount=200),
            Tx(date="2024-02-29",time="12:00",type="Transfer",to="Bank",amount=600,fee=8),
            Tx(date="2024-02-29",time="15:00",amount=2345))
        val book=Book(rows=transactions)
        val feb=book.timeline.window("2024-02-01","2024-03-01")
        assertEquals(listOf(transactions[3],transactions[2]),feb)
        assertEquals(37647L,book.timeline.carry("2024-03-01"))
        assertTrue(book.timeline.window("2024-03-01","2024-02-01").isEmpty())
        val themed=book.copy(s=book.s.copy(accent="Plum")).apply{prepare(book)}
        assertSame(book.timeline,themed.timeline)
        val changed=book.copy(rows=transactions.drop(1)).apply{prepare(book)}
        assertNotSame(book.timeline,changed.timeline)
        val payload=json.toJson(book)
        assertFalse(payload.contains("cumulative"))
        assertEquals(feb,json.fromJson(payload,Book::class.java).timeline.window("2024-02-01","2024-03-01"))
    }

    @Test fun compareRepeatedMonthTotals(){
        val start=LocalDate.of(2016,1,1)
        val dates=List(3650){start.plusDays(it.toLong()).toString()}
        val book=Book(rows=List(100000){Tx(id=it.toString(),date=dates[it%dates.size],time="12:00",amount=it+100L)})
        val build=measureNanoTime{book.timeline}
        val all=book.timeline.sorted
        val ranges=List(24){val d=start.plusMonths(it*4L); d.toString() to d.plusMonths(1).toString()}
        fun query(indexed:Boolean)=ranges.map{(lo,hi)->
            val list=if(indexed)book.timeline.window(lo,hi) else all.filter{it.date>=lo&&it.date<hi}
            list.sumOf{it.spent()}
        }
        val expected=query(false)
        repeat(3){assertEquals(expected,query(true))}
        fun median(indexed:Boolean)=List(7){measureNanoTime{assertEquals(expected,query(indexed))}}.sorted()[3]
        val scan=median(false)
        val indexed=median(true)
        println("100k rows, 24 month totals, median of 7 (ns): index build=$build scan=$scan indexed=$indexed")
    }
}
