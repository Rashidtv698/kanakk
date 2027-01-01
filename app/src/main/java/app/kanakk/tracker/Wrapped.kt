package app.kanakk.tracker

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val fullMonth = DateTimeFormatter.ofPattern("MMMM",Locale.ENGLISH)
private val initials = DateTimeFormatter.ofPattern("MMMMM",Locale.ENGLISH)
private fun Int.purchases() = if(this == 1) "1 purchase" else "$this purchases"

@Composable
fun WrappedButton(data: YearSpend, names: Map<Long,Category>, today: LocalDate) {
    var visible by rememberSaveable(data.year) { mutableStateOf(false) }
    Surface(onClick = { visible = true },shape = RoundedCornerShape(18.dp),color = Lime,contentColor = Ink) {
        Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${data.year} Wrapped",fontSize = 21.sp,fontWeight = FontWeight.Black)
                Text("View spending highlights",style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.Default.KeyboardArrowRight,null,Modifier.size(32.dp))
        }
    }
    if(visible) Wrapped(data,names,today) { visible = false }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Wrapped(data: YearSpend, names: Map<Long,Category>, today: LocalDate, close: () -> Unit) {
    val pager = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val current = pager.currentPage
    Dialog(onDismissRequest = close,properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(),color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp,end = 8.dp,top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${data.year} Wrapped",fontSize = 22.sp,fontWeight = FontWeight.Black)
                        Text(if(data.year == today.year) "Year so far" else "Full year",
                            color = MaterialTheme.colorScheme.primary,fontWeight = FontWeight.Bold)
                    }
                    IconButton(close) { Icon(Icons.Default.Close,"Close Wrapped") }
                }
                Row(Modifier.fillMaxWidth().padding(20.dp,14.dp),horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(4) {
                        Spacer(Modifier.weight(1f).height(5.dp).background(if(it <= current)
                            MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(4.dp)))
                    }
                }
                HorizontalPager(state = pager,modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                    WrappedPage(page,data,names)
                }
                Row(Modifier.fillMaxWidth().padding(16.dp,10.dp),Arrangement.SpaceBetween,Alignment.CenterVertically) {
                    TextButton({ scope.launch { pager.animateScrollToPage(current-1) } },
                        enabled = current > 0,modifier = Modifier.heightIn(min = 48.dp)) { Text("Back") }
                    Text("${current+1} of 4",Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Button({
                        if(current == 3) close() else scope.launch { pager.animateScrollToPage(current+1) }
                    },modifier = Modifier.heightIn(min = 48.dp)) { Text(if(current == 3) "Done" else "Next") }
                }
            }
        }
    }
}

@Composable
private fun WrappedPage(page: Int, data: YearSpend, names: Map<Long,Category>) {
    fun name(id: Long) = names[id]?.name ?: "Other"
    val title = when(page) {
        0 -> "Total spending"
        1 -> "Top category"
        2 -> "Highest-spending month"
        else -> "Largest purchase"
    }
    val amount = when(page) {
        0 -> data.total
        1 -> data.leaders.first().second
        2 -> data.peakMonths.first().total
        else -> data.largest.first().paise
    }
    val ties = when(page) {
        1 -> data.leaders.size
        2 -> data.peakMonths.size
        3 -> data.largest.size
        else -> 1
    }
    LazyColumn(Modifier.fillMaxSize(),contentPadding = PaddingValues(horizontal = 18.dp,vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                .background(if(Night.current) Color(0xFF032821) else Pine)) {
                Column(Modifier.padding(start = 20.dp,end = 16.dp,top = 24.dp)) {
                    Text(title,Modifier.semantics { heading() },color = Lime,fontWeight = FontWeight.Bold,fontSize = 19.sp)
                    val value = rupees(amount)
                    val size = when { value.length > 12 -> 24; value.length > 8 -> 33; else -> 48 }
                    Text(value,color = Color.White,fontWeight = FontWeight.Black,fontSize = size.sp,lineHeight = (size+10).sp)
                    Text(when {
                        ties > 1 -> "$ties tied · amount shown for each"
                        page == 0 -> data.count.purchases()
                        page == 1 -> name(data.leaders.first().first)
                        page == 2 -> data.peakMonths.first().month.format(fullMonth)
                        else -> data.largest.first().date.format(dayFormat)
                    },color = Color.White,fontSize = 18.sp,fontWeight = FontWeight.SemiBold)
                }
                Panorama(Modifier.fillMaxWidth().aspectRatio(2.35f))
            }
        }
        when(page) {
            0 -> {
                item {
                    Highlight(R.drawable.pic_history,"Days with purchases",data.activeDays.toString())
                    Highlight(R.drawable.pic_stats,"Categories used",data.categoryTotals.size.toString())
                    Highlight(R.drawable.pic_bills,"Average purchase",
                        rupees((data.total + data.count/2) / data.count))
                }
                item { Text("Swipe or tap Next for your highlights.",color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            1 -> items(data.categoryTotals) { (id,total) ->
                val label = name(id)
                Highlight(illustration(label),label,rupees(total))
                Box(Modifier.fillMaxWidth().height(7.dp).background(MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(4.dp))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((total.toDouble()/data.total).toFloat())
                        .background(MaterialTheme.colorScheme.primary,RoundedCornerShape(4.dp)))
                }
            }
            2 -> {
                item {
                    Row(Modifier.fillMaxWidth().height(114.dp),horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom) {
                        data.months.forEach { month ->
                            Column(Modifier.weight(1f),horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.fillMaxWidth().height((82f * (month.total.toDouble()/amount).toFloat()).dp)
                                    .background(if(month.total == amount) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,RoundedCornerShape(6.dp)))
                                Text(month.month.format(initials),style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                items(data.peakMonths) { month ->
                    Highlight(R.drawable.pic_stats,month.month.format(fullMonth),month.count.purchases())
                }
            }
            3 -> items(data.largest) { entry ->
                val category = name(entry.category)
                Highlight(illustration(entry.note,category),entry.note.ifEmpty { category },rupees(entry.paise))
                Text(listOfNotNull(category.takeIf { entry.note.isNotBlank() },entry.date.format(dayFormat)).joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(Modifier.padding(top = 12.dp))
            }
        }
    }
}

@Composable
private fun Highlight(icon: Int,label: String,value: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),verticalAlignment = Alignment.CenterVertically) {
        Pic(icon,38.dp)
        Text(label,Modifier.weight(1f),fontWeight = FontWeight.SemiBold)
        Text(value,Modifier.widthIn(max = 154.dp),fontWeight = FontWeight.Bold,color = MaterialTheme.colorScheme.primary)
    }
}
