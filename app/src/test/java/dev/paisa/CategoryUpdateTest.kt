package dev.paisa

import org.junit.Assert.*
import org.junit.Test

class CategoryUpdateTest {
    private val tx=Tx(category="🍛 Food",amount=5550,receipt=uid(),note="One, two\nthree")
    private val transfer=Tx(type="Transfer",category="",to="Bank",fee=15,amount=100)
    private val book=Book(Settings(cats=Settings().cats+Category(tx.category)),listOf(tx,transfer))
    private fun csv(vararg rows:Tx)=Book(rows=rows.toList()).csv()

    @Test fun changeOnlyCategoryAndReverse(){
        val changed=tx.copy(category="Food")
        val preview=previewCategories(book,csv(changed))
        assertEquals(listOf(changed,transfer),preview.result.rows)
        assertEquals(book.balances(),preview.result.balances())
        assertEquals(book.s,preview.result.s)
        assertEquals(1,preview.categoryChanges!!.values.sum())
        assertEquals(book,previewCategories(preview.result,book.csv()).result)
        assertThrows(IllegalArgumentException::class.java){previewCategories(preview.result,csv(changed))}
    }

    @Test fun rejectWholeFileOnMismatch(){
        val changed=tx.copy(category="Food")
        for(invalid in listOf(changed,transfer.copy(amount=200),transfer.copy(category="Other"),
            transfer.copy(id=uid()),transfer.copy(note="changed"))){
            assertThrows(IllegalArgumentException::class.java){previewCategories(book,csv(changed,invalid))}
        }
        assertThrows(IllegalArgumentException::class.java){previewCategories(book,csv(tx.copy(category="Unknown")))}
    }

    @Test fun organizeAddsMissingCategoriesAndRetiresAliases(){
        val old=book.copy(s=book.s.copy(cats=listOf(Category(tx.category),Category("🍜 Food"),Category("Custom"))))
        val result=previewCategories(old,csv(tx.copy(category="Food")),organize=true).result
        assertEquals(listOf("Custom","Food"),result.s.cats.map{it.name})
        assertEquals("🍲",result.s.cats.last().icon)
        assertEquals(tx.receipt,result.rows.first().receipt)
        assertEquals(defaultCategories.size,defaultCategories.distinctBy{it.name.categoryKey()}.size)
        assertEquals(" food ".categoryKey(),tx.category.categoryKey())
        assertNotEquals("Food › Tea".categoryKey(),"Food Tea".categoryKey())
    }

    @Test fun preserveLabelsNeededByBudgetsAndUneditedRows(){
        val target=csv(tx.copy(category="Fuel"))
        val budgeted=book.copy(s=book.s.copy(budgets=mapOf("2026-12|"+tx.category to 100L)))
        val partial=book.copy(rows=book.rows+tx.copy(id=uid()))
        for(source in listOf(budgeted,partial)){
            val result=previewCategories(source,target,organize=true).result
            assertEquals(source.s,result.s)
        }
    }
}
