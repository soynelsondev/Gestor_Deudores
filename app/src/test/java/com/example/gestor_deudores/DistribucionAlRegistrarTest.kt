package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.DistribucionAbono
import org.junit.Assert.assertEquals
import org.junit.Test

class DistribucionAlRegistrarTest {

    @Test
    fun testDistribucionCobroManualSinReparto() {
        val abonoId = 50
        val montoAbono = 25.0

        val distribucion = DistribucionAbono(
            abonoId = abonoId,
            pedidoId = null,
            tipoAbono = "COBRO_MANUAL",
            montoUsd = montoAbono,
            material = 0.0,
            transporte = 0.0,
            insumos = 0.0,
            miPago = 0.0,
            ganancia = 0.0,
            origen = "SIN_REPARTO",
            fechaMillis = System.currentTimeMillis()
        )

        assertEquals("COBRO_MANUAL", distribucion.tipoAbono)
        assertEquals("SIN_REPARTO", distribucion.origen)
        assertEquals(25.0, distribucion.montoUsd, 0.001)
        assertEquals(0.0, distribucion.ganancia, 0.001)
        assertEquals(0.0, distribucion.material, 0.001)
    }

    @Test
    fun testDistribucionPersonalNoAfecta() {
        val abonoId = 51
        val montoAbono = 100.0

        val distribucion = DistribucionAbono(
            abonoId = abonoId,
            pedidoId = null,
            tipoAbono = "NO_AFECTA",
            montoUsd = montoAbono,
            material = 0.0,
            transporte = 0.0,
            insumos = 0.0,
            miPago = 0.0,
            ganancia = 0.0,
            origen = "EXACTO",
            fechaMillis = System.currentTimeMillis()
        )

        assertEquals("NO_AFECTA", distribucion.tipoAbono)
        assertEquals(100.0, distribucion.montoUsd, 0.001)
        assertEquals(0.0, distribucion.ganancia, 0.001)
    }
}
