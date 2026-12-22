package com.kuralpay.core.oem

import org.junit.Assert.assertEquals
import org.junit.Test

class OemAutostartTest {

    @Test
    fun `xiaomi family`() {
        assertEquals(OemBrand.XIAOMI, OemAutostart.detect("Xiaomi", "Redmi"))
        assertEquals(OemBrand.XIAOMI, OemAutostart.detect("Xiaomi", "POCO"))
    }

    @Test
    fun `coloros family`() {
        assertEquals(OemBrand.OPPO, OemAutostart.detect("OPPO", "OPPO"))
        assertEquals(OemBrand.OPPO, OemAutostart.detect("realme", "realme"))
        assertEquals(OemBrand.OPPO, OemAutostart.detect("OnePlus", "OnePlus"))
    }

    @Test
    fun `vivo family`() {
        assertEquals(OemBrand.VIVO, OemAutostart.detect("vivo", "vivo"))
        assertEquals(OemBrand.VIVO, OemAutostart.detect("vivo", "iQOO"))
    }

    @Test
    fun `samsung and huawei`() {
        assertEquals(OemBrand.SAMSUNG, OemAutostart.detect("samsung", "samsung"))
        assertEquals(OemBrand.HUAWEI, OemAutostart.detect("HUAWEI", "HONOR"))
        assertEquals(OemBrand.HUAWEI, OemAutostart.detect("HONOR", "HONOR"))
    }

    @Test
    fun `everything else is generic`() {
        assertEquals(OemBrand.OTHER, OemAutostart.detect("Google", "google"))
        assertEquals(OemBrand.OTHER, OemAutostart.detect("", ""))
    }

    @Test
    fun `only generic has no shortcut screens`() {
        OemBrand.entries.forEach { brand ->
            assertEquals(brand.name, brand == OemBrand.OTHER, brand.components.isEmpty())
        }
    }
}
