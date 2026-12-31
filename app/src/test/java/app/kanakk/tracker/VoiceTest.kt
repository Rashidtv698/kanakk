package app.kanakk.tracker

import org.junit.Assert.*
import org.junit.Test

class VoiceTest {
    @Test fun teaInBothLanguages() {
        val tea = SpokenExpense("20","Food","Tea")
        for (phrase in listOf("Tea twenty rupees","ചായയ്ക്ക് ഇരുപത് രൂപ","ചായ ₹൨൦","Tea ₹20.00"))
            assertEquals(phrase,tea,parseSpoken(phrase))
    }
    @Test fun digitsAndWords() {
        assertEquals("125",parseSpoken("bus one hundred and twenty five").amount)
        assertEquals("Travel",parseSpoken("ബസ് മുപ്പത് രൂപ").category)
        assertEquals("1250.5",parseSpoken("petrol ₹1,250.50").amount)
        assertEquals("25",parseSpoken("ചായ ഇരുപത്തഞ്ച് രൂപ").amount)
        assertEquals("Entertainment",parseSpoken("movie fifty").category)
    }
    @Test fun neverGuess() {
        for (phrase in listOf("tea","tea 20 or 30","tea 20 bus 10","tea 20 30","tea minus ten",
            "tea -50","tea twenty thousand","tea 1.234","tea 0","tea twenty or thirty","ചായയ്ക്ക് കുറച്ച് രൂപ"))
            assertNull(phrase,parseSpoken(phrase).amount)
    }
}
