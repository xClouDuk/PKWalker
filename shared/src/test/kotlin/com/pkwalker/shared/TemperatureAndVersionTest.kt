package com.pkwalker.shared

import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.shared.model.TemperatureUnit
import com.pkwalker.shared.model.WeatherCondition
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.update.AppVersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TemperatureAndVersionTest {

    @Test
    fun `defaultUnitForCountry selects Fahrenheit for US and Celsius elsewhere`() {
        assertEquals(TemperatureUnit.FAHRENHEIT, TemperatureFormatter.defaultUnitForCountry("US"))
        assertEquals(TemperatureUnit.FAHRENHEIT, TemperatureFormatter.defaultUnitForCountry("us"))
        assertEquals(TemperatureUnit.CELSIUS, TemperatureFormatter.defaultUnitForCountry("GB"))
        assertEquals(TemperatureUnit.CELSIUS, TemperatureFormatter.defaultUnitForCountry("JP"))
        assertEquals(TemperatureUnit.CELSIUS, TemperatureFormatter.defaultUnitForCountry(null))
        assertEquals(TemperatureUnit.CELSIUS, TemperatureFormatter.defaultUnitForCountry(""))
    }

    @Test
    fun `formatRounded converts Celsius to Fahrenheit accurately`() {
        assertEquals("0\u00B0C", TemperatureFormatter.formatRounded(0.0, TemperatureUnit.CELSIUS))
        assertEquals("32\u00B0F", TemperatureFormatter.formatRounded(0.0, TemperatureUnit.FAHRENHEIT))
        assertEquals("68\u00B0F", TemperatureFormatter.formatRounded(20.0, TemperatureUnit.FAHRENHEIT))
        assertNull(TemperatureFormatter.formatRounded(null, TemperatureUnit.FAHRENHEIT))
    }

    @Test
    fun `formatBadge respects weather toggle and temperature unit`() {
        assertEquals(
            "WX OFF",
            TemperatureFormatter.formatBadge(WeatherState(enabled = false, temperatureC = 11.4), TemperatureUnit.CELSIUS)
        )
        val rain = WeatherState(enabled = true, condition = WeatherCondition.RAIN, temperatureC = 11.4)
        assertEquals("RAIN 11\u00B0C", TemperatureFormatter.formatBadge(rain, TemperatureUnit.CELSIUS))
        assertEquals("RAIN 53\u00B0F", TemperatureFormatter.formatBadge(rain, TemperatureUnit.FAHRENHEIT))
    }

    @Test
    fun `AppVersionComparator compares release tags semantically`() {
        assertTrue(AppVersionComparator.isNewerVersion("v1.2.3", "1.2.2"))
        assertFalse(AppVersionComparator.isNewerVersion("v1.2.2", "1.2.2"))
        assertFalse(AppVersionComparator.isNewerVersion("v1.2.1", "1.2.2"))
        assertTrue(AppVersionComparator.isNewerVersion("v2.0", "1.9.9"))
        assertTrue(AppVersionComparator.isNewerVersion("v1.10.0", "1.2.9"))
        assertEquals("v1.2.2", AppVersionComparator.normalizeDisplayVersion("1.2.2"))
        assertEquals("v1.2.3", AppVersionComparator.normalizeDisplayVersion("v1.2.3"))
    }

    @Test
    fun `mergeSyncedSession preserves newer temperature unit preference`() {
        val local = StrollSession(
            temperatureUnit = TemperatureUnit.CELSIUS,
            temperatureUnitManuallySet = false,
            updatedAtEpochMs = 1000L
        )
        val incoming = StrollSession(
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
            temperatureUnitManuallySet = true,
            updatedAtEpochMs = 2000L
        )
        val merged = PkWalkerEngine.mergeSyncedSession(local, incoming)
        assertEquals(TemperatureUnit.FAHRENHEIT, merged.temperatureUnit)
        assertTrue(merged.temperatureUnitManuallySet)
    }
}
