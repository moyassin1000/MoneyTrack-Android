package com.moneytrack.expensemanager
import org.junit.Assert.*
import org.junit.Test
import java.time.YearMonth
class LedgerTest {
    @Test fun exactMoney() { assertEquals(1050L,Ledger.parseMoney("10.50")); assertEquals(1050L,Ledger.parseMoney("١٠٫٥٠"));assertNull(Ledger.parseMoney("-1"));assertNull(Ledger.parseMoney("1.999"));assertNull(Ledger.parseMoney("0")) }
    @Test fun totals() { val entries=listOf(Entry("1",10000,true,"Salary","","2026-12-01"),Entry("2",2500,false,"Food","","2026-12-02"),Entry("3",5000,false,"Other","","2026-11-02")); val month=Ledger.monthly(entries,YearMonth.of(2026,12));assertEquals(7500L,Ledger.total(month,true)-Ledger.total(month,false));assertEquals("75.00",Ledger.format(7500)) }
}
