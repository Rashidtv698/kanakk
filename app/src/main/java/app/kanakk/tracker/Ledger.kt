package app.kanakk.tracker

import java.time.LocalDate
import java.time.YearMonth

private val input = Regex("""[0-9]{1,10}(?:\.[0-9]{1,2})?""")

fun parsePaise(text: String): Long? {
    val value = text.trim()
    if (!input.matches(value)) return null
    return value.toBigDecimal().movePointRight(2).longValueExact().takeIf { it > 0 }
}

fun decimal(paise: Long) = paise.toBigDecimal().movePointLeft(2).stripTrailingZeros().toPlainString()

fun rupees(paise: Long): String {
    val digits = (paise / 100).toString()
    val head = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    val fraction = if (paise % 100 == 0L) "" else "." + (paise % 100).toString().padStart(2, '0')
    return "₹" + (if (head.isEmpty()) "" else "$head,") + digits.takeLast(3) + fraction
}

data class Purchase(
    val paise: Long, val category: Long, val date: LocalDate,
    val note: String = "", val id: Long = 0, val created: Long? = null
) {
    init { require(paise > 0) }
}

fun YearMonth.days() = atDay(1).toEpochDay()..atEndOfMonth().toEpochDay()

class Ledger(val entries: List<Purchase>) {
    val total = entries.sumOf { it.paise }
    val daily = entries.groupBy { it.date }
    fun spentOn(date: LocalDate): Long = daily[date].orEmpty().sumOf { it.paise }
    val categories = entries.groupBy { it.category }.mapValues { (_, items) -> items.sumOf { it.paise } }
        .toList().sortedByDescending { it.second }
}

fun repeatedPreset(previous: Long?, now: Long): Boolean =
    previous != null && now - previous in 0L..1200L

fun <T> List<T>.moveButton(from: Int, to: Int): List<T> =
    toMutableList().apply { add(to, removeAt(from)) }

fun <T> List<T>.withoutButton(index: Int): List<T> =
    toMutableList().apply { removeAt(index) }


fun amountKey(value: String, key: String): String = when {
    key == "⌫" -> value.dropLast(1)
    key == "." -> if ('.' in value) value else value.ifEmpty { "0" } + "."
    key.length != 1 || key[0] !in '0'..'9' -> value
    '.' in value -> if (value.substringAfter('.').length < 2) value + key else value
    value == "0" -> key
    value.length >= 10 -> value
    else -> value + key
}
