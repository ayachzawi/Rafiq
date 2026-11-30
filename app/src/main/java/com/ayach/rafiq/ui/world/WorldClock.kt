package com.ayach.rafiq.ui.world

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.util.Calendar

/** Sky colours and light for the companion's world, following the user's real local time. */
data class SkyLook(val top: Color, val bottom: Color, val sunLux: Float, val isNight: Boolean)

object WorldClock {
    private data class Key(val hour: Float, val top: Color, val bottom: Color, val lux: Float)

    // Hand-picked keyframes; colours blend between them.
    private val keys = listOf(
        Key(0f, Color(0xFF0E1A33), Color(0xFF243A5E), 18_000f),
        Key(5f, Color(0xFF1C2A4D), Color(0xFF5A5E8C), 25_000f),
        Key(6.5f, Color(0xFF8FC9E8), Color(0xFFFFD3B0), 60_000f),
        Key(9f, Color(0xFFA9E6F5), Color(0xFFE6F8F1), 100_000f),
        Key(16f, Color(0xFFBDEEF2), Color(0xFFE6F8F1), 100_000f),
        Key(18f, Color(0xFFF6B48E), Color(0xFFFFE2B8), 55_000f),
        Key(19.5f, Color(0xFF3B3F78), Color(0xFFC77D8F), 28_000f),
        Key(21f, Color(0xFF14213F), Color(0xFF2E3F66), 18_000f),
        Key(24f, Color(0xFF0E1A33), Color(0xFF243A5E), 18_000f),
    )

    fun nowHour(): Float {
        val c = Calendar.getInstance()
        return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f
    }

    fun look(hour: Float = nowHour()): SkyLook {
        val h = ((hour % 24f) + 24f) % 24f
        val i = keys.indexOfLast { it.hour <= h }.coerceIn(0, keys.size - 2)
        val a = keys[i]
        val b = keys[i + 1]
        val f = ((h - a.hour) / (b.hour - a.hour)).coerceIn(0f, 1f)
        return SkyLook(
            top = lerp(a.top, b.top, f),
            bottom = lerp(a.bottom, b.bottom, f),
            sunLux = a.lux + (b.lux - a.lux) * f,
            isNight = h < 5.5f || h >= 20f,
        )
    }
}
