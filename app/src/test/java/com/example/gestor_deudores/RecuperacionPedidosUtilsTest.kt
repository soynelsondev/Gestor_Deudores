package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.PedidoCostoLinea
import org.junit.Assert.assertEquals
import org.junit.Test

class RecuperacionPedidosUtilsTest {

    @Test
    fun testTipoDetalleRecuperadoVSinDetalle() {
        val lineaRecuperada = PedidoCostoLinea(
            pedidoId = 100,
            sobre = "MATERIAL",
            nombre = "Franela Sublimada",
            costoCentavos = 1500L,
            tipoDetalle = "RECUPERADO"
        )

        val lineaSinDetalle = PedidoCostoLinea(
            pedidoId = 101,
            sobre = "INSUMOS",
            nombre = "Sin detalle",
            costoCentavos = 800L,
            tipoDetalle = "SIN_DETALLE"
        )

        assertEquals("RECUPERADO", lineaRecuperada.tipoDetalle)
        assertEquals("SIN_DETALLE", lineaSinDetalle.tipoDetalle)
        assertEquals(1500L, lineaRecuperada.costoCentavos)
        assertEquals(800L, lineaSinDetalle.costoCentavos)
    }
}
