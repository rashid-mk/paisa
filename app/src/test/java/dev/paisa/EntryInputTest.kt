package dev.paisa

import org.junit.Assert.*
import org.junit.Test

class EntryInputTest {
    @Test fun deviceKeyboardAndExpressions(){
        assertEquals("",normaliseEntryAmount(""))
        assertEquals("12.",normaliseEntryAmount("12,"))
        assertEquals(1250L,minor(normaliseEntryAmount("12,50")!!))
        assertEquals(-1250L,minor(normaliseEntryAmount("−12.50")!!))
        assertEquals("25+",normaliseEntryAmount("25+"))
        assertEquals(3500L,minor(normaliseEntryAmount("25+20÷2")!!))
    }

    @Test fun ambiguousPasteNeverSilentlyChangesMagnitude(){
        for(input in listOf("1,000","2,500.50","₹12","8".repeat(81),"12a34")){
            assertNull(normaliseEntryAmount(input))
        }
    }
}
