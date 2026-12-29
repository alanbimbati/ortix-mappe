package app.vela.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * Off for good in Ortix Mappe: the imagery Vela draws is Esri's, whose terms do not clearly allow
 * an app without a key. The holder stays so the code that reads it is the one upstream.
 */
object SatelliteLayer {
    val on = mutableStateOf(false)
    fun init(context: Context) = Unit
    fun set(context: Context, value: Boolean) = Unit
}
