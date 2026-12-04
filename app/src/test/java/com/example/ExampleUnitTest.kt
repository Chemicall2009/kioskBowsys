package com.example

import com.example.model.DeviceRole
import com.example.model.KioskSettings
import com.example.model.KioskSlide
import com.example.model.SlideType
import com.example.viewmodel.AppMode
import com.example.viewmodel.KioskViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun slaveWithAutostartEnabledStartsInAutostartMode() {
        val settings = KioskSettings(
            deviceRole = DeviceRole.SLAVE,
            autoStart = true,
            autoStartDelaySec = 5
        )
        assertEquals(AppMode.AUTOSTART, KioskViewModel.resolveInitialAppMode(settings))
    }

    @Test
    fun slaveWithAutostartDisabledStartsOnQrStandbyScreen() {
        val settings = KioskSettings(
            deviceRole = DeviceRole.SLAVE,
            autoStart = false
        )
        assertEquals(AppMode.SLAVE_QR, KioskViewModel.resolveInitialAppMode(settings))
    }

    @Test
    fun masterAlwaysStartsInControlPanel() {
        val settings = KioskSettings(
            deviceRole = DeviceRole.MASTER,
            autoStart = true
        )
        assertEquals(AppMode.CONTROL_PANEL, KioskViewModel.resolveInitialAppMode(settings))
    }

    @Test
    fun resolvesSavedEnabledSlideOrFallsBackToFirstEnabled() {
        val slides = listOf(
            KioskSlide(id = "s1", title = "Slide 1", type = SlideType.PRESET, enabled = false),
            KioskSlide(id = "s2", title = "Slide 2", type = SlideType.PRESET, enabled = true),
            KioskSlide(id = "s3", title = "Slide 3", type = SlideType.PRESET, enabled = true)
        )
        assertEquals(2, KioskViewModel.resolveInitialSlideIndex(slides, "s3"))
        assertEquals(1, KioskViewModel.resolveInitialSlideIndex(slides, "s1"))
        assertEquals(1, KioskViewModel.resolveInitialSlideIndex(slides, null))
    }
}
