package app.vela.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * Ortix Mappe never asks Google anything. Vela has a switch here; this fork keeps the holder, so
 * the code that reads it stays as it is upstream, with the answer fixed. The network allow-list
 * ([it.ortix.mappe.rete.Confine]) refuses Google's hosts on its own as well.
 */
object GoogleFree {
    val on = mutableStateOf(true)

    /** A short Google Maps link is never resolved: that is a request to Google. */
    val resolveLinks = mutableStateOf(false)

    fun setResolveLinks(context: Context, value: Boolean) = Unit

    fun init(context: Context) { app.vela.core.data.NoGoogle.enabled = true }

    fun set(context: Context, value: Boolean) = Unit
}
