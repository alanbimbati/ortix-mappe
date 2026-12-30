package app.vela.core.location

import android.location.Location
import android.os.Build

/** The fix's speed accuracy in m/s, or null when it has none. Android 7.1 reports none. */
fun Location.speedAccuracyOrNull(): Float? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasSpeedAccuracy()) speedAccuracyMetersPerSecond else null

/** The fix's bearing accuracy in degrees, or null when it has none. Android 7.1 reports none. */
fun Location.bearingAccuracyOrNull(): Float? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasBearingAccuracy()) bearingAccuracyDegrees else null
