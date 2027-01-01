package app.kanakk.tracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

private val shortMonth = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
private val dateLabel = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)

@Composable
fun CategoryChart(ledger: Ledger, names: Map<Long, Category>, open: (Long) -> Unit, compact: Boolean = false) {
    if (ledger.total == 0L) return
    val parts = ledger.categories
    val onOpen by rememberUpdatedState(open)
    val palette = listOf(0xFF00867D,0xFFB699E5,0xFFFFBB42,0xFFFF8266,0xFF6098DA,0xFF83AF39,0xFFE988BC)
    val colors = parts.mapIndexed { index, _ -> Color(palette[index % palette.size]) }
    val ring: @Composable (Modifier) -> Unit = { bounds ->
        Box(bounds,contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Spending by category, breakdown below" }
                .pointerInput(parts) {
                    detectTapGestures { point ->
                        val dx = point.x - size.width / 2f
                        val dy = point.y - size.height / 2f
                        val radius = size.width / 2f
                        if (hypot(dx, dy) in (radius * .61f)..radius) {
                            val angle = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 450.0) % 360.0
                            categoryAt(parts, ledger.total, angle)?.let(onOpen)
                        }
                    }
                }) {
                val stroke = size.minDimension * .155f
                val diameter = size.minDimension - stroke
                var start = -90f
                parts.forEachIndexed { i, (_, value) ->
                    val span = (360.0 * value / ledger.total).toFloat()
                    val gap = 0f
                    drawArc(colors[i], start + gap / 2, span - gap, false,
                        Offset(stroke / 2, stroke / 2), Size(diameter, diameter), style = Stroke(stroke))
                    start += span
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ledger.entries.size.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(if (ledger.entries.size == 1) "entry" else "entries", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val legend: @Composable (Modifier) -> Unit = { bounds ->
        Column(bounds) {
            parts.forEachIndexed { index, (id, value) ->
                val name = names[id]?.name ?: "Other"
                Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Show purchases") { open(id) }
                    .heightIn(min = if (compact) 42.dp else 50.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pic(illustration(name), if (compact) 29.dp else 36.dp)
                    Box(Modifier.padding(start = 4.dp).size(7.dp).background(colors[index],CircleShape))
                    Text(name, Modifier.weight(1f).padding(horizontal = 5.dp), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
                    if(!compact) Text("%.1f%%".format(Locale.ENGLISH, value * 100.0 / ledger.total),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(rupees(value), Modifier.padding(start = 3.dp), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                if(index < parts.lastIndex) HorizontalDivider()
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Text(if(compact) "Spending breakdown" else "Spending by category",
            Modifier.padding(vertical = 8.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (compact && maxWidth >= 314.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f &&
                parts.none { rupees(it.second).length > 9 }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 138.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    ring(Modifier.size((this@BoxWithConstraints.maxWidth * .385f).coerceAtMost(175.dp)))
                    legend(Modifier.weight(1f))
                }
            } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ring(Modifier.padding(vertical = 10.dp).size(170.dp))
                legend(Modifier.fillMaxWidth())
            }
        }
        HorizontalDivider(Modifier.padding(top = 10.dp))
    }
}

private fun PeriodSpend.label(): String {
    val days = if (end.dayOfMonth == 1) "1" else "1–${end.dayOfMonth}"
    return "$days ${end.format(dateLabel)}"
}

@Composable
fun ComparisonPanel(vm: Tracker, month: YearMonth, today: LocalDate, ledger: Ledger) {
    val previous by remember(vm, month) { vm.previousMonth(month) }.collectAsStateWithLifecycle(null)
    val prior = previous ?: return
    val comparison = remember(month, today, ledger, prior) { compareSpending(month, today, ledger, prior) }
    val change = comparison.difference
    val percentage = comparison.percentage?.let { " (%.1f%%)".format(Locale.ENGLISH, abs(it)) }.orEmpty()
    val summary = when {
        change == 0L -> "No change"
        change > 0 -> "${rupees(change)} more$percentage"
        else -> "${rupees(-change)} less$percentage"
    }
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Compared with last month", style = MaterialTheme.typography.labelLarge)
            Text(summary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
            HorizontalDivider()
            listOf(comparison.selected, comparison.previous).forEach { period ->
                Row(Modifier.fillMaxWidth()) {
                    Text(period.label(), Modifier.weight(1f))
                    Text(rupees(period.amount), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun YearPanel(vm: Tracker, year: Int, today: LocalDate, names: Map<Long,Category>, selectYear: (Int) -> Unit, open: (YearMonth) -> Unit) {
    val report by remember(vm, year) { vm.yearReport(year) }.collectAsStateWithLifecycle(null)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            IconButton({ selectYear(year - 1) }, enabled = year > 1) { Icon(Icons.Default.KeyboardArrowLeft, "Previous year") }
            Text(year.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            IconButton({ selectYear(year + 1) }, enabled = year < today.year) { Icon(Icons.Default.KeyboardArrowRight, "Next year") }
        }
        val data = report?.takeIf { it.year == year }
        if (data == null) {
            CircularProgressIndicator()
            return@Column
        }
        SpendingHero(if (year == today.year) "Year so far" else "Total spent in $year", data.total,
            if (data.count == 1) "1 purchase" else "${data.count} purchases")
        if (data.count > 0) {
            WrappedButton(data, names, today)
        } else {
            Text("Add a purchase to see your $year Wrapped recap.")
        }
        Text("Monthly spending", style = MaterialTheme.typography.titleLarge)
        Text("Tap a month to open History", style = MaterialTheme.typography.bodySmall)
        val peak = data.months.maxOf { it.total }.coerceAtLeast(1L)
        val current = YearMonth.from(today)
        val track = MaterialTheme.colorScheme.surfaceVariant
        val fill = MaterialTheme.colorScheme.primary
        Column {
            data.months.forEach { row ->
                val future = row.month > current
                Row(Modifier.fillMaxWidth().clickable(enabled = !future, onClickLabel = "Open history") { open(row.month) }
                    .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(row.month.format(shortMonth), Modifier.width(48.dp),
                        fontWeight = if (row.month == current) FontWeight.Bold else FontWeight.Normal)
                    Canvas(Modifier.weight(1f).height(12.dp)) {
                        val corners = CornerRadius(size.height / 2)
                        drawRoundRect(track, cornerRadius = corners, alpha = if (future) .35f else 1f)
                        if (row.total > 0) {
                            val width = max(2.dp.toPx(), size.width * (row.total.toDouble() / peak).toFloat())
                            drawRoundRect(if (row.total == peak) Color(0xFFF6A514) else fill, size = Size(width, size.height), cornerRadius = corners)
                        }
                    }
                    Text(if (future) "Upcoming" else rupees(row.total), Modifier.padding(start = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (future) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
