package app.kanakk.tracker

data class SpokenExpense(val amount: String?, val category: String?, val note: String)

private val numbers = buildMap<String,Int> {
    listOf(
        "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen",
        "പൂജ്യം ഒന്ന് രണ്ട് മൂന്ന് നാല് അഞ്ച് ആറ് ഏഴ് എട്ട് ഒമ്പത് പത്ത് പതിനൊന്ന് പന്ത്രണ്ട് പതിമൂന്ന് പതിനാല് പതിനഞ്ച് പതിനാറ് പതിനേഴ് പതിനെട്ട് പത്തൊമ്പത്"
    ).forEach { line -> line.split(" ").forEachIndexed { i, word -> put(word,i) } }
    listOf("twenty thirty forty fifty sixty seventy eighty ninety",
        "ഇരുപത് മുപ്പത് നാൽപ്പത് അമ്പത് അറുപത് എഴുപത് എൺപത് തൊണ്ണൂറ്").forEach { line ->
        line.split(" ").forEachIndexed { i, word -> put(word,20 + i*10) }
    }
    put("ഒരു",1); put("രണ്ടു",2); put("മൂന്നു",3); put("അഞ്ചു",5); put("ഒൻപത്",9)
    put("പത്തു",10); put("ഇരുപതു",20); put("നാല്പത്",40); put("അന്‍പത്",50)
    put("നൂറ്",100); put("നൂറു",100); put("ഇരുനൂറ്",200); put("അഞ്ഞൂറ്",500); put("ആയിരം",1000)
    put("ഇരുപത്തഞ്ച്",25); put("മുപ്പത്തഞ്ച്",35); put("നാൽപ്പത്തഞ്ച്",45); put("എഴുപത്തഞ്ച്",75)
}
private val items = listOf(
    Triple("Tea","Food","tea chai ചായ ചായക്ക് ചായയ്ക്ക് ചായക്കു ചായയ്‌ക്ക്"),
    Triple("Coffee","Food","coffee കാപ്പി കാപ്പിക്ക് കോഫി"),
    Triple("Lunch","Food","lunch ഊണ് ഊണിന് ഉച്ചഭക്ഷണം"),
    Triple("Food","Food","food dinner breakfast snacks meals ഭക്ഷണം ഭക്ഷണത്തിന് ബിരിയാണി"),
    Triple("Bus","Travel","bus ബസ് ബസ്സ് ബസ്സിന് ബസിന്"),
    Triple("Travel","Travel","train cab taxi travel auto ഓട്ടോ യാത്ര ട്രെയിൻ"),
    Triple("Petrol","Fuel","petrol പെട്രോൾ പെട്രോളിന്"),
    Triple("Fuel","Fuel","diesel fuel ഡീസൽ"),
    Triple("Shopping","Shopping","shopping groceries grocery ഷോപ്പിംഗ് സാധനങ്ങൾ"),
    Triple("Bills","Bills","rent electricity bills bill വാടക ബിൽ"),
    Triple("Recharge","Recharge","recharge റീചാർജ്"),
    Triple("Movie","Entertainment","movie movies cinema entertainment സിനിമ")
)
private fun belowHundred(words: List<String>): Int? {
    if (words.size == 1) return numbers[words.first()]
    if (words.size != 2) return null
    val tens = numbers[words[0]] ?: return null
    val unit = numbers[words[1]] ?: return null
    return (tens + unit).takeIf { tens in 20..90 && tens % 10 == 0 && unit in 1..9 }
}

private fun wordAmount(words: List<String>): Int? {
    val i = words.indexOf("hundred")
    if (i < 0) return belowHundred(words)
    val hundreds = when(i) { 0 -> 1; 1 -> numbers[words.first()] ?: return null; else -> return null }
    if (hundreds !in 1..9) return null
    val tail = words.drop(i + 1)
    if (tail.isEmpty()) return hundreds * 100
    val rest = belowHundred(if(tail.first() == "and") tail.drop(1) else tail) ?: return null
    return (hundreds * 100 + rest).takeIf { rest in 1..99 }
}

private val amountToken = Regex("""(?:\d+|\d{1,3}(?:,\d{2})*,\d{3})(?:\.\d{1,2})?""")
private val currency = setOf("rs","rs.","inr","rupee","rupees","രൂപ","രൂപയ്ക്ക്","രൂപക്ക്")
private val fillers = setOf("for","spent","on","paid","i","cost","fare","വാങ്ങി","കൊടുത്തു")

fun parseSpoken(text: String): SpokenExpense {
    val tokens = text.take(300).lowercase().map { if(it.isDigit()) it.digitToInt().digitToChar() else it }
        .joinToString("").replace("₹"," ").replace(Regex("""(?<=[a-z])-(?=[a-z])""")," ")
        .trim().trimEnd('.','!').split(Regex("""\s+""")).map { it.trim(',') }.filter { it.isNotBlank() }
    val matches = items.filter { row -> row.third.split(" ").any { it in tokens } }
    val item = matches.singleOrNull()
    val rest = tokens.filterNot { it in currency || it in fillers || it in item?.third.orEmpty().split(" ") }
    val number = rest.singleOrNull()?.takeIf { amountToken.matches(it) }?.replace(",","")
        ?: wordAmount(rest)?.toString()
    val amount = number?.let(::parsePaise)?.let(::decimal)
    return SpokenExpense(amount, item?.second, item?.first.orEmpty())
}
