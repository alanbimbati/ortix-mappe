package it.ortix.mappe

import android.app.Application
import app.vela.ui.AppVisibility
import it.ortix.mappe.civici.Civici
import it.ortix.mappe.civici.GestoreCivici
import it.ortix.mappe.sync.OrtixSync
import it.ortix.mappe.ui.inglese
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Ciò che Ortix aggiunge all'avvio di Vela. */
object Avvio {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun avvia(a: Application) {
        Civici.inglese = inglese()
        GestoreCivici.avvia(a)
        OrtixSync.avvia(a)
        // L'unione parte quando l'app torna in primo piano e quando la si lascia: mai mentre è ferma.
        scope.launch {
            AppVisibility.foreground.first { it }
            AppVisibility.foreground.collect {
                Civici.inglese = inglese()
                if (OrtixSync.stato.value.cartella != null) OrtixSync.sincronizza(a) else OrtixSync.daOrtix(a)
            }
        }
    }
}
