package it.ortix.mappe.rete

import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.Dns

/**
 * Il confine della rete: ogni client HTTP dell'app risolve i nomi da qui, e un sito fuori da
 * [Servizi] non viene né risolto né contattato. Vale anche per i rinvii, che OkHttp risolve allo
 * stesso modo. I domini di Google non sono nell'elenco, quindi una richiesta a Google non esce
 * nemmeno se il codice ereditato da Vela la tentasse.
 */
object Confine : Dns {
    private val fermate = AtomicInteger()

    /** Quante richieste sono state fermate da quando l'app è aperta. */
    val bloccate: Int get() = fermate.get()

    override fun lookup(hostname: String): List<InetAddress> {
        if (!Servizi.consentito(hostname)) {
            fermate.incrementAndGet()
            throw UnknownHostException("$hostname non è tra i servizi usati da Ortix Mappe")
        }
        return Dns.SYSTEM.lookup(hostname)
    }
}
