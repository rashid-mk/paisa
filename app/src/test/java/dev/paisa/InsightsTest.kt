package dev.paisa

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class InsightsTest {
    private val end=YearMonth.of(2026,12)
    private val rows=listOf(
        Tx(date="2026-06-30",amount=500,category="Food"),
        Tx(date="2026-07-01",amount=800,category="Food"),
        Tx(date="2026-08-10",amount=4000,category="Travel"),
        Tx(date="2026-12-01",amount=100000,category="Food"),
        Tx(date="2026-12-02",type="Refund",amount=14000,category="Food"),
        Tx(date="2026-12-10",amount=200000,category="Travel",account="Bank"),
        Tx(date="2026-12-11",amount=50000,type="Income",category="Food"),
        Tx(date="2026-12-14",amount=300000,type="Transfer",to="Bank",fee=1200),
        Tx(date="2027-01-01",amount=700,category="Food")
    )
    private val timeline=Timeline(rows)

    @Test fun detailsOnlyShowContributorsToTheSelectedSlice(){
        val month=timeline.window("2026-12-01","2027-01-01")
        assertEquals(emptyList<Tx>(),month.insightTransactions(null,false))
        assertEquals(listOf("Refund","Expense"),month.insightTransactions("Food",false).map{it.type})
        assertEquals(listOf("Income"),month.insightTransactions("Food",true).map{it.type})
        assertEquals(1200L,month.insightTransactions("Fees",false).single().fee)
        assertEquals(emptyList<Tx>(),month.insightTransactions(null,true))
    }

    @Test fun switchingCategoriesAndClearing(){
        fun trend(category:String?)=timeline.sixMonthTrend(end,1,false,category,JournalFilter()).map{it.second}
        assertEquals(listOf(800L,0L,0L,0L,0L,86000L),trend("Food"))
        assertEquals(listOf(0L,4000L,0L,0L,0L,200000L),trend("Travel"))
        assertEquals(1200L,trend("Fees").last())
        assertEquals(287200L,trend(null).last())
        assertEquals(50000L,timeline.sixMonthTrend(end,1,true,"Food",JournalFilter()).last().second)
    }

    @Test fun categoryKeepsOriginalSliceColor(){
        val slices=timeline.window("2026-12-01","2027-01-01").pieSlices(false)
        assertEquals(Slice("Travel",200000,0),slices.first())
        assertEquals(Slice("Food",86000,1),slices.single{it.name=="Food"})
        assertEquals(Slice("Fees",1200,2),slices.last())
    }

    @Test fun customMonthAndFilters(){
        val cash=JournalFilter(account="Cash")
        assertEquals(87200L,timeline.sixMonthTrend(end,1,false,null,cash).last().second)
        assertEquals(0L,timeline.sixMonthTrend(end,1,false,"Travel",cash).last().second)
        val totals=timeline.sixMonthTrend(end,15,false,"Food",cash)
        assertEquals("NOV" to 86000L,totals[4])
        assertEquals("DEC" to 700L,totals.last())
    }
}
