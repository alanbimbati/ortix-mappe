package app.vela

import it.ortix.mappe.ui.inItaliano
import org.junit.Assert.assertEquals
import org.junit.Test

class CategorieOrtixTest {
    @Test fun generiNoti() {
        assertEquals("Indirizzo", inItaliano("Address"))
        assertEquals("Caffè", inItaliano("Coffee shop"))
        assertEquals("Scuola dell'infanzia", inItaliano("kindergarten"))
        assertEquals("Ristorante giapponese", inItaliano("Japanese restaurant"))
    }

    @Test fun unGenereSconosciutoRestaComEra() = assertEquals("Blood bank", inItaliano("Blood bank"))
}
