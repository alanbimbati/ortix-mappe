package it.ortix.mappe.rete

import java.net.UnknownHostException
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfineTest {
    private val google = listOf(
        "www.google.com", "google.com", "maps.google.com", "maps.googleapis.com", "mt1.google.com",
        "fonts.gstatic.com", "lh3.googleusercontent.com", "maps.app.goo.gl", "streetviewpixels-pa.googleapis.com",
    )

    @Test fun nessunDominioDiGoogle() {
        google.forEach { assertFalse(it, Servizi.consentito(it)) }
        val parole = listOf("google", "gstatic", "goo.gl", "youtube", "doubleclick", "ggpht")
        Servizi.tutti.flatMap { it.indirizzi }.forEach { h -> assertTrue(h, parole.none { it in h }) }
    }

    @Test fun ilNomeDeveEssereEsatto() {
        assertTrue(Servizi.consentito("photon.komoot.io"))
        assertTrue(Servizi.consentito("Photon.Komoot.IO."))
        assertFalse(Servizi.consentito("photon.komoot.io.esempio.it"))
        assertFalse(Servizi.consentito("altro.photon.komoot.io"))
    }

    @Test fun ilClientSiFermaPrimaDellaRete() {
        val prima = Confine.bloccate
        val client = OkHttpClient.Builder().dns(Confine).build()
        google.forEach { h ->
            assertThrows(UnknownHostException::class.java) {
                client.newCall(Request.Builder().url("https://$h/").build()).execute().close()
            }
        }
        assertTrue(Confine.bloccate >= prima + google.size)
    }

    @Test fun iClientDerivatiEreditanoIlConfine() {
        val client = OkHttpClient.Builder().dns(Confine).build().newBuilder().build()
        assertTrue(client.dns === Confine)
    }
}
