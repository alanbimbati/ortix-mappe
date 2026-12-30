package it.ortix.mappe.sync

/** Che cosa fare della cartella predefinita in Ortix quando l'app torna in primo piano. */
object Predefinita {
    enum class Passo { NIENTE, PROPONI, ADOTTA }

    /**
     * [scelta]: la preferenza della cartella esiste (anche vuota, cioè scollegata a mano).
     * [ortix]: Ortix è installato e riconosce l'app. [assegnata]: ha già dato la cartella.
     * [proposta]: la proposta è già stata mostrata una volta.
     */
    fun passo(scelta: Boolean, ortix: Boolean, assegnata: Boolean, proposta: Boolean): Passo = when {
        scelta || !ortix -> Passo.NIENTE
        assegnata -> Passo.ADOTTA
        proposta -> Passo.NIENTE
        else -> Passo.PROPONI
    }
}
