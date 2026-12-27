package com.masap.app.ui

import java.text.DateFormat
import java.util.Date

/** Da formato corto a una fecha (día y hora) según el idioma del dispositivo. */
fun formatDate(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(millis))
