package com.example.gestor_deudores

import com.example.gestor_deudores.ui.Resumen.DesglosePagoItem
import com.example.gestor_deudores.ui.Resumen.USAR_LINEAS_EN_RADIOGRAFIA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumenViewModelLineasTest {

    @Test
    fun testInterruptorUsarLineasEnRadiografiaActivo() {
        assertTrue("La constante USAR_LINEAS_EN_RADIOGRAFIA debe estar en true", USAR_LINEAS_EN_RADIOGRAFIA)
    }

    @Test
    fun testEstructuraDesglosePagoItemConSubItems() {
        val subItemsMaterial = listOf(
            DesglosePagoItem("Franela Oversize", 39.0, 75f),
            DesglosePagoItem("Taza 11oz", 13.0, 25f)
        )

        val itemPadre = DesglosePagoItem(
            concepto = "Material Base",
            montoUsd = 52.0,
            porcentaje = 52f,
            subItems = subItemsMaterial
        )

        assertEquals("Material Base", itemPadre.concepto)
        assertEquals(52.0, itemPadre.montoUsd, 0.001)
        assertEquals(2, itemPadre.subItems.size)
        assertEquals("Franela Oversize", itemPadre.subItems[0].concepto)
        assertEquals(39.0, itemPadre.subItems[0].montoUsd, 0.001)
    }
}
