package com.example.autoclicker.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {
    private val formatter = SimpleDateFormat(
        "yyyy-MM-dd HH:mm:ss",
        Locale.getDefault(),
    )

    fun format(timestamp: Long?): String {
        if (timestamp == null) return "暂无"
        return formatter.format(Date(timestamp))
    }
}
