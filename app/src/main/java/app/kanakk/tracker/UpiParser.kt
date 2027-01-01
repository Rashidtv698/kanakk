package app.kanakk.tracker

import java.security.MessageDigest

val paymentApps = linkedMapOf(
    "com.google.android.apps.nbu.paisa.user" to "Google Pay",
    "com.phonepe.app" to "PhonePe",
    "net.one97.paytm" to "Paytm",
    "in.org.npci.upiapp" to "BHIM"
)
data class ParsedUpi(val key: String,val amount: Long,val merchant: String)

private val exclude = Regex("""(?i)\b(receiv\w*|credit\w*|otp|pin|request\w*|collect\w*|fail\w*|unsuccessful|pending|process\w*|refund\w*|revers\w*|cancel\w*|declin\w*|rejected|cashback|reward\w*|mandate|scheduled|awaiting|initiated|incomplete|unsuccessful|not|couldn.t|offer|win|verify|remind\w*|declined|unsent|scheduled|withdraw\w*|dispute\w*)\b""")
private val ref = Regex("""(?i)\b(?:upi\s*(?:transaction|txn|ref(?:erence)?)|transaction|txn|utr)\s*(?:id|no\.?|number)?\s*[:#-]?\s*([a-z0-9]{8,35})\b""")
private const val MONEY = """(?:₹|INR|Rs\.?)\s*(\d{1,10}|\d{1,3}(?:,\d{2})*,\d{3})(?:\.(\d{1,2}))?"""
private val paid = Regex("""(?i)^(?:you\s+)?(?:successfully\s+)?(?:paid|sent|transferred)\s+$MONEY(?:\s+successfully)?\s+to\s+(.+)$""")
private val sent = Regex("""(?i)^$MONEY\s+(?:was\s+)?(?:successfully\s+)?(?:paid|sent|transferred)(?:\s+successfully)?\s+to\s+(.+)$""")
private val success = Regex("""(?i)^payment\s+(?:of\s+)?$MONEY\s+to\s+(.+?)\s+(?:was\s+)?successful[.!]?$""")
private val safeName = Regex("""[\p{L}\p{M}][\p{L}\p{M}\s.&'-]{0,49}""")

fun parseUpi(source: String,fields: List<String>,notificationKey: String,posted: Long): ParsedUpi? {
    if (source !in paymentApps || fields.isEmpty() || fields.any { it.length > 800 || exclude.containsMatchIn(it) }) return null
    val patterns = when(paymentApps[source]) {
        "Google Pay" -> listOf(paid,sent,success)
        "PhonePe" -> listOf(sent,paid,success)
        "BHIM","Paytm" -> listOf(paid,sent,success)
        else -> return null
    }
    val references = fields.flatMap { ref.findAll(it).map { m -> m.groupValues[1] } }.distinct()
    if(references.size > 1) return null
    val candidates = fields.distinct().mapNotNull { field ->
        val line = field.trim().replace(Regex("""\s+""")," ")
        val m = patterns.firstNotNullOfOrNull { it.matchEntire(line) } ?: return@mapNotNull null
        val (whole,fraction,tail) = m.destructured
        val value = parsePaise(whole.replace(",","") + if(fraction.isEmpty()) "" else "." + fraction) ?: return null
        val payee = tail.split(Regex("""(?i)\s+(?:via|using|from|on|at|upi|utr|txn|transaction|successfully)\b"""),2)[0].trim(' ','.','!','-')
        if(tail.startsWith("you ",true) || payee.isBlank() || payee.equals("you",true) || payee.equals("you successfully",true)) return null
        val merchant = payee.takeIf { safeName.matches(it) && !it.contains(Regex("""(?i)\b(bank|account|a/c|ifsc)\b""")) }.orEmpty()
        value to merchant
    }.distinct()
    val (amount,merchant) = candidates.singleOrNull() ?: return null
    val values = fields.flatMap { Regex("(?i)"+MONEY).findAll(it).map { m ->
        parsePaise(m.groupValues[1].replace(",","") + m.groupValues[2].let { part -> if(part.isBlank()) "" else "." + part })
    } }
    if(values.any { it != amount }) return null
    val identity = references.singleOrNull()?.let { "ref|" + it.uppercase() }
        ?: "alert|$notificationKey|$posted|$amount"
    val digest = MessageDigest.getInstance("SHA-256").digest("$source|$identity".toByteArray())
    return ParsedUpi(digest.joinToString("") { "%02x".format(it) },amount,merchant)
}
