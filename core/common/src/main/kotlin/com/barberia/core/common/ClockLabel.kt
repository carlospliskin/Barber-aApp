package com.barberia.core.common

/**
 * HORA-12: minutos del día → «9:30 a.m.» / «5:00 p.m.» (12 horas, como se dice en México). 1440 (cierra a
 * medianoche) sale «12:00 a.m.». Solo para mostrar: lo que se guarda o se lee de un formulario va en [hhmm24].
 */
fun clock12(minute: Int): String {
    val m = Math.floorMod(minute, MINUTES_PER_DAY)
    val h = m / 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "%d:%02d %s".format(h12, m % 60, if (h < 12) AM else PM)
}

/** HORA-12: una hora en punto, corta, para ejes y resúmenes («2 p.m.»). */
fun hour12(hour: Int): String {
    val h = Math.floorMod(hour, 24)
    return "%d %s".format(if (h % 12 == 0) 12 else h % 12, if (h < 12) AM else PM)
}

/** HORA-12: minutos del día → «09:30» (24 h). Para guardar y leer formularios, no para mostrar. */
fun hhmm24(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

private const val MINUTES_PER_DAY = 24 * 60
private const val AM = "a.m."
private const val PM = "p.m."
