package app.kanakk.tracker

import org.junit.Assert.*
import org.junit.Test

class UpiParserTest {
    private val app = paymentApps.keys.first()
    @Test fun outgoingOnly() {
        for(source in paymentApps.keys) {
            assertEquals(8000L,parseUpi(source,listOf("You paid ₹80 to Cafe"),"a",1)?.amount)
            assertEquals(125050L,parseUpi(source,listOf("₹1,250.50 sent to Tea Shop"),"b",1)?.amount)
            assertEquals(12345678L,parseUpi(source,listOf("You paid ₹1,23,456.78 to Cafe"),"d",1)?.amount)
            assertEquals("Cafe",parseUpi(source,listOf("Payment of Rs. 80 to Cafe successful"),"b",1)?.merchant)
        }
        assertNull(parseUpi("other",listOf("Paid ₹80 to Cafe"),"a",1))
        for(bad in listOf("OTP","PIN","credited","Refunded","collect request","failed","pending","processing","reversed","cancelled","not successful","cashback","received"))
            assertNull(bad,parseUpi(app,listOf("Paid ₹80 to Cafe",bad),"a",1))
        for(bad in listOf("Paid ₹0 to Cafe","Paid ₹50.345 to Cafe","₹80 paid to you","Cafe paid you ₹80","Send ₹80 to Cafe","Paid ₹80 to Cafe ₹30"))
            assertNull(bad,parseUpi(app,listOf(bad),"a",1))
    }
    @Test fun privateStableKeys() {
        val alert = listOf("Paid ₹80 to Cafe","UPI Ref: 123456789012")
        val first = parseUpi(app,alert,"one",1)!!
        assertEquals(first.key,parseUpi(app,alert,"two",2)!!.key)
        assertNotEquals(first.key,parseUpi(app,listOf("Paid ₹80 to Cafe","UPI Ref: 123456789013"),"one",1)!!.key)
        assertEquals("",parseUpi(app,listOf("Paid ₹80 to name@bank"),"one",1)!!.merchant)
    }
}
