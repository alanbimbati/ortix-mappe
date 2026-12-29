package it.ortix.mappe.ui

import app.vela.ui.AppLocale

/** Le pagine aggiunte da Ortix sono in italiano e in inglese: le altre lingue di Vela non sono incluse. */
fun testo(italiano: String, inglese: String): String = if (AppLocale.effective().language == "en") inglese else italiano

fun inglese(): Boolean = AppLocale.effective().language == "en"

/** 1234567 come «1.234.567». */
fun migliaia(n: Int): String = java.text.NumberFormat.getIntegerInstance(AppLocale.effective()).format(n)

/** 2026-12-26 come «26/12/2026». */
fun giorno(iso: String): String = iso.split('-').takeIf { it.size == 3 }?.let { "${it[2]}/${it[1]}/${it[0]}" } ?: iso
