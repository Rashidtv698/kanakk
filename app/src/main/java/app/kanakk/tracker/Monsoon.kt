package app.kanakk.tracker

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

val Lime = Color(0xFFE2FA42)
val Pine = Color(0xFF005749)
val Ink = Color(0xFF092C23)
val Night = staticCompositionLocalOf { false }
private val paper = Color(0xFFFFFBF2)
private val darkPaper = Color(0xFF051F1A)

internal fun monsoonPalette(dark: Boolean) = if (dark) darkColorScheme(
        primary = Lime, onPrimary = Ink, secondary = Color(0xFF99E0C5),
        background = darkPaper, surface = darkPaper, onSurface = Color(0xFFF5F9ED),
        onBackground = Color(0xFFF5F9ED), surfaceContainer = Color(0xFF10362E),
        surfaceContainerHigh = Color(0xFF153E35), onSurfaceVariant = Color(0xFFBED5C9),
        secondaryContainer = Color(0xFF275345), onSecondaryContainer = Lime,
        surfaceVariant = Color(0xFF24433C), outlineVariant = Color(0xFF305348),
        outline = Color(0xFF89A599), surfaceTint = Color.Transparent
    ) else lightColorScheme(
        primary = Pine, onPrimary = Color.White, secondary = Pine, background = paper, surface = paper,
        onBackground = Color(0xFF071F19), onSurface = Color(0xFF071F19), onSurfaceVariant = Color(0xFF506259),
        secondaryContainer = Color(0xFFE1F5D8), onSecondaryContainer = Ink,
        surfaceVariant = Color(0xFFECEEDC), surfaceContainer = Color(0xFFF1F3E3),
        surfaceContainerHigh = paper, outline = Color(0xFF779285), outlineVariant = Color(0xFFDDDCD1),
        surfaceTint = Color.Transparent
    )
@Composable
fun Monsoon(dark: Boolean, content: @Composable () -> Unit) {
    val palette = monsoonPalette(dark)
    CompositionLocalProvider(Night provides dark) {
        MaterialTheme(colorScheme = palette, shapes = Shapes(small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(21.dp)), content = content)
    }
}

fun illustration(label: String, fallback: String = ""): Int {
    val s = label.lowercase().trim()
    return when {
        s in listOf("+ add","add","add expense") -> R.drawable.pic_add
        s in listOf("tea","coffee","chai","chaya") -> R.drawable.pic_tea
        s in listOf("food","lunch","breakfast","dinner","snacks","meal") -> R.drawable.pic_food
        s in listOf("travel","bus","train","cab","taxi") -> R.drawable.pic_bus
        s in listOf("fuel","petrol","diesel") -> R.drawable.pic_fuel
        s in listOf("shopping","groceries","grocery") -> R.drawable.pic_shop
        s in listOf("bills","bill","rent","internet","electricity") -> R.drawable.pic_bills
        s in listOf("phone","recharge","mobile") -> R.drawable.pic_phone
        s in listOf("entertainment","movie","movies","cinema","film","theatre","theater","ott") -> R.drawable.pic_movie
        s == "more" -> R.drawable.pic_more
        fallback.isNotBlank() -> illustration(fallback)
        else -> R.drawable.pic_other
    }
}

fun pastel(icon: Int) = when(icon) {
    R.drawable.pic_movie -> Color(0xFFFFDFE9)
    R.drawable.pic_tea, R.drawable.pic_phone -> Color(0xFFDDF5D6)
    R.drawable.pic_bus, R.drawable.pic_hands -> Color(0xFFF0E3FB)
    R.drawable.pic_fuel -> Color(0xFFFFE6DA)
    R.drawable.pic_bills, R.drawable.pic_shop -> Color(0xFFE5E6FF)
    R.drawable.pic_more -> Color(0xFFF0EEE8)
    R.drawable.pic_add -> Lime
    else -> Color(0xFFFFEFC8)
}

@Composable
fun Pic(icon: Int, size: Dp = 42.dp, tint: Color = pastel(icon)) {
    Image(painterResource(icon), null, Modifier.size(size).background(tint, RoundedCornerShape(27)).padding(size * .14f))
}

@Composable
fun Brand(small: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.kanakk_badge), null, Modifier.size(if (small) 32.dp else 42.dp))
        Text("Kanakk", Modifier.padding(start = 4.dp), fontWeight = FontWeight.Black,
            color = if (Night.current) Color.White else Ink, letterSpacing = (-.8).sp, fontSize = if (small) 20.sp else 27.sp)
    }
}

@Composable
fun Panorama(modifier: Modifier = Modifier, dark: Boolean = Night.current) {
    Image(Hills.scene(dark).asImageBitmap(), null, modifier, contentScale = ContentScale.FillBounds)
}

@Composable
fun SpendingHero(label: String, value: Long, detail: String, large: Boolean = false) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp))) {
        Panorama(Modifier.matchParentSize())
        val text = rupees(value)
        Column(Modifier.fillMaxWidth().heightIn(min = if (large) 174.dp else 138.dp)
            .padding(start = 19.dp, top = 14.dp, bottom = if (large) 33.dp else 24.dp, end = 8.dp),
            verticalArrangement = Arrangement.Center) {
            Text(label, fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
            val size = when { text.length > 12 -> 23; text.length > 9 -> 30; text.length > 6 -> 39; large -> 53; else -> 40 }
            Text(text, fontSize = size.sp, lineHeight = (size+6).sp, color = Color.White, fontWeight = FontWeight.Black,
                letterSpacing = (-1.3).sp)
            Text(detail, fontSize = if (detail.length > 21) 14.sp else 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MonthPicker(selected: YearMonth, now: YearMonth, choose: (YearMonth) -> Unit) {
    var show by remember { mutableStateOf(false) }
    var year by remember(selected) { mutableIntStateOf(selected.year) }
    Row(Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp,MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
        .clickable { year = selected.year; show = true }.heightIn(min = 43.dp).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Default.DateRange, null, Modifier.size(18.dp))
        Text(selected.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)), fontWeight = FontWeight.Bold)
        Icon(Icons.Default.KeyboardArrowDown, "Choose month", Modifier.size(18.dp))
    }
    if (show) AlertDialog(onDismissRequest = { show = false }, title = {
        Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween,Alignment.CenterVertically) {
            IconButton({ year-- },enabled = year > 1) { Icon(Icons.Default.KeyboardArrowLeft,"Previous year") }
            Text(year.toString())
            IconButton({ year++ },enabled = year < now.year) { Icon(Icons.Default.KeyboardArrowRight,"Next year") }
        }
    }, text = {
        Column {
            (1..12).chunked(3).forEach { months ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                    months.forEach {
                        val month = YearMonth.of(year,it)
                        TextButton({ choose(month); show = false }, enabled = month <= now,
                            modifier = Modifier.background(if(month == selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, RoundedCornerShape(14.dp))) {
                            Text(month.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)))
                        }
                    }
                }
            }
        }
    }, confirmButton = { TextButton({ choose(now); show = false }) { Text("This month") } },
        dismissButton = { TextButton({ show = false }) { Text("Cancel") } })
}

@Composable
fun Shortcuts(count: Int, go: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(R.drawable.pic_repeat, R.drawable.pic_hands).forEachIndexed { index, icon ->
            Row(Modifier.weight(1f).heightIn(min = 62.dp).clip(RoundedCornerShape(15.dp))
                .background(if (Night.current) MaterialTheme.colorScheme.surfaceContainer else pastel(icon))
                .clickable { go(index+5) }.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(icon), null, Modifier.size(29.dp), tint = if (Night.current) Lime else Ink)
                Text(if (index == 0) "Recurring" else "Lent & Borrowed", Modifier.weight(1f),
                    fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp)
                if(index == 0 && count > 0) Text(count.toString(), Modifier.background(Lime,CircleShape).padding(horizontal = 6.dp,vertical = 1.dp),
                    color = Ink,fontWeight = FontWeight.Bold,fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun Dock(page: Int, enabled: Boolean, select: (Int) -> Unit) {
    Surface(shadowElevation = 9.dp, shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 72.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            listOf("Home","History","Add","Insights","Settings").forEachIndexed { i, label ->
                if (i == 2) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    FloatingActionButton({ if(enabled) select(2) }, Modifier.size(54.dp), shape = CircleShape,
                        containerColor = Lime, contentColor = Ink) { Icon(Icons.Default.Add,"Add expense",Modifier.size(32.dp)) }
                } else {
                    val on = page == i || (page > 4 && i == 0)
                    val color = if(on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    Column(Modifier.weight(1f).clickable { select(i) }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        when(i) {
                            0 -> Icon(Icons.Default.Home,null,Modifier.size(25.dp),tint = color)
                            1 -> Icon(painterResource(R.drawable.pic_history),null,Modifier.size(25.dp),tint = color)
                            3 -> Icon(painterResource(R.drawable.pic_stats),null,Modifier.size(25.dp),tint = color)
                            else -> Icon(Icons.Default.Settings,null,Modifier.size(25.dp),tint = color)
                        }
                        Text(label, fontSize = 11.sp, lineHeight = 16.sp, color = color,
                            fontWeight = if(on) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
