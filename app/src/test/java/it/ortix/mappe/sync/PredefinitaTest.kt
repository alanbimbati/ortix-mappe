package it.ortix.mappe.sync

import it.ortix.mappe.sync.Predefinita.Passo
import org.junit.Assert.assertEquals
import org.junit.Test

class PredefinitaTest {
    @Test fun `chi ha gia scelto una cartella resta com e`() {
        assertEquals(Passo.NIENTE, Predefinita.passo(scelta = true, ortix = true, assegnata = true, proposta = false))
        assertEquals(Passo.NIENTE, Predefinita.passo(scelta = true, ortix = true, assegnata = false, proposta = false))
    }

    @Test fun `senza Ortix non succede niente`() {
        assertEquals(Passo.NIENTE, Predefinita.passo(scelta = false, ortix = false, assegnata = false, proposta = false))
    }

    @Test fun `la cartella data da Ortix si adotta senza chiedere`() {
        assertEquals(Passo.ADOTTA, Predefinita.passo(scelta = false, ortix = true, assegnata = true, proposta = false))
        assertEquals(Passo.ADOTTA, Predefinita.passo(scelta = false, ortix = true, assegnata = true, proposta = true))
    }

    @Test fun `la proposta si fa una volta sola`() {
        assertEquals(Passo.PROPONI, Predefinita.passo(scelta = false, ortix = true, assegnata = false, proposta = false))
        assertEquals(Passo.NIENTE, Predefinita.passo(scelta = false, ortix = true, assegnata = false, proposta = true))
    }
}
