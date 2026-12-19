package dev.paisa

import org.junit.Assert.*
import org.junit.Test

class PieTest {
    @Test fun referenceSharesAndLabels(){
        val parts=sectors(listOf(388L,202L,167L,126L,58L,58L).mapIndexed{i,n->Slice("C$i",n,i)})
        assertEquals(360f,parts.last().end,0f)
        assertEquals(6,labelOffsets(parts,66f,48f,4).size)
        parts.zipWithNext().forEach{(a,b)-> assertEquals(a.end,b.start,0f)}
        for(p in parts){
            assertEquals(0f,p.opacity(0f),0f)
            assertEquals(1f,p.opacity(1f),0f)
        }
    }

    @Test fun crowdedLabelsDoNotOverlapOrDropSectors(){
        val parts=sectors(List(28){Slice("C$it",if(it==0)1000L else 1L,it)})
        assertEquals(28,parts.size)
        val offsets=labelOffsets(parts,65f,48f,4)
        offsets.entries.groupBy{it.key.right}.values.forEach{side->
            assertTrue(side.size<=4)
            side.map{it.value}.sorted().zipWithNext().forEach{(a,b)->assertTrue(b-a>=47.99f)}
        }
    }

    @Test fun singleAndEmpty(){
        assertTrue(sectors(emptyList()).isEmpty())
        val only=sectors(listOf(Slice("Food",300L,2))).single()
        assertEquals(360f,only.end,0f)
        assertEquals(palette[2],only.color)
        assertEquals(0f,labelOffsets(listOf(only),70f,48f,4).getValue(only),0f)
    }
}
