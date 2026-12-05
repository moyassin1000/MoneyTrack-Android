package com.moneytrack.expensemanager

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

data class Entry(val id: String, val cents: Long, val income: Boolean, val category: String, val note: String, val date: String, val account: String = "cash", val transfer: String = "")
object Ledger {
    fun parseMoney(raw: String): Long? = try {
        val normalized = raw.trim().map { ch ->
            when {
                ch in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
                ch in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
                ch == '٫' -> '.'
                else -> ch
            }
        }.joinToString("")
        if (!normalized.matches(Regex("[0-9]{1,9}([.][0-9]{1,2})?"))) null
        else BigDecimal(normalized).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact().takeIf { it > 0 }
    } catch (_: Exception) { null }
    fun total(entries: List<Entry>, income: Boolean): Long = entries.filter { it.income == income && it.transfer.isEmpty() }.sumOf { it.cents }
    fun monthly(entries: List<Entry>, month: YearMonth): List<Entry> = entries.filter {
        runCatching { YearMonth.from(LocalDate.parse(it.date)) == month }.getOrDefault(false)
    }
    fun format(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString()
}
