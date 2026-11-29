package com.openminis.app.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Direction resolution must prefer the most specific (longest) matching
 * phrase: "تم شحن رصيدك بمبلغ" (credit) contains the generic debit keyword
 * "تم شحن", and a top-up must never log as an expense.
 */
class ExpenseParserDirectionTest {

    @Test
    fun topUpWithSpecificCreditPhrase_isCredit() {
        val parsed = ExpenseParser.parse(null, "تم شحن رصيدك بمبلغ 100 جنيه من فودافون كاش")
        assertEquals(ExpenseParser.Direction.CREDIT, parsed?.direction)
        assertEquals(100.0, parsed?.amount ?: 0.0, 0.001)
        assertEquals("EGP", parsed?.currency)
    }

    @Test
    fun plainDebit_isDebit() {
        val parsed = ExpenseParser.parse(null, "تم خصم 250.50 EGP من حسابك لدى Carrefour")
        assertEquals(ExpenseParser.Direction.DEBIT, parsed?.direction)
        assertEquals(250.50, parsed?.amount ?: 0.0, 0.001)
    }

    @Test
    fun debitKeywordOnly_noAmount_noRecord() {
        assertNull(ExpenseParser.parse(null, "تم خصم العمولة الشهرية"))
    }

    @Test
    fun englishCredit_isCredit() {
        val parsed = ExpenseParser.parse(null, "You received $75.00 from John")
        assertEquals(ExpenseParser.Direction.CREDIT, parsed?.direction)
        assertEquals("USD", parsed?.currency)
    }
}
