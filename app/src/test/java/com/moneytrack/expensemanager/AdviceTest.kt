package com.moneytrack.expensemanager
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
class AdviceTest {
    @Test fun remainingAndTransfer(){
        val rows=listOf(Entry("1",3000,false,"Food","","2026-12-01"),Entry("2",9000,false,"Transfer","","2026-12-01","cash","t"),Entry("3",1000,false,"Food","","2026-12-31"))
        val a=advice(rows,10000,LocalDate.of(2026,12,5))
        assertEquals(3000L,a.spent);assertEquals(7000L,a.remaining);assertEquals(7000L/27,a.dailyAllowance);assertEquals(18600L,a.projected)
    }
    @Test fun overBudget(){val a=advice(listOf(Entry("1",3000,false,"Food","","2026-12-01")),1000,LocalDate.of(2026,12,5));assertEquals(-2000L,a.remaining);assertEquals(0L,a.dailyAllowance)}
}
