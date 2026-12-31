package app.kanakk.tracker

import org.junit.Assert.assertEquals
import org.junit.Test

class KeypadTest {
    private fun enter(keys: String) = keys.fold("") { value, key -> amountKey(value,key.toString()) }

    @Test fun amountLimitsAndCorrection() {
        assertEquals("70.5", enter("0070..512⌫"))
        assertEquals("0.25", enter(".25"))
        assertEquals("1234567890.99", enter("12345678901.999"))
        assertEquals("", enter("⌫"))
        assertEquals(null, parsePaise(enter("0.00")))
        assertEquals(7050L, parsePaise(enter("70.50")))
    }
}
