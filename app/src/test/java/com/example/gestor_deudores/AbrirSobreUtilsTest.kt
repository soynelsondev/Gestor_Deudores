package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.PedidoCostoLinea
import com.example.gestor_deudores.data.utils.SubItemRadiografia
import com.example.gestor_deudores.data.utils.abrirSobre
import com.example.gestor_deudores.data.utils.consolidarSubItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AbrirSobreUtilsTest {

    @Test
    fun testAbrirSobreConLineasGuardadas() {
        val sobreUsd = 10.00 // $10.00 en este sobre
        val lineasPedido = listOf(
            PedidoCostoLinea(pedidoId = 1, sobre = "MATERIAL", nombre = "Franela Oversize", costoCentavos = 1500L),
            PedidoCostoLinea(pedidoId = 1, sobre = "MATERIAL", nombre = "Taza 11oz", costoCentavos = 500L)
        )

        val resultado = abrirSobre("MATERIAL", sobreUsd, lineasPedido)

        assertEquals(2, resultado.size)
        assertEquals("Franela Oversize", resultado[0].nombre)
        assertEquals(750L, resultado[0].centavos) // $7.50
        assertEquals("Taza 11oz", resultado[1].nombre)
        assertEquals(250L, resultado[1].centavos) // $2.50

        val sumaCentavos = resultado.sumOf { it.centavos }
        assertEquals(1000L, sumaCentavos)
    }

    @Test
    fun testAbrirSobreSinLineasGeneraSinDetalle() {
        val sobreUsd = 15.83 // $15.83
        val resultado = abrirSobre("INSUMOS", sobreUsd, emptyList())

        assertEquals(1, resultado.size)
        assertEquals("Sin detalle", resultado[0].nombre)
        assertEquals(1583L, resultado[0].centavos)
        assertTrue(resultado[0].sinDetalle)
    }

    @Test
    fun testAbrirSobreMontoCeroRetornaVacio() {
        val lineas = listOf(
            PedidoCostoLinea(pedidoId = 1, sobre = "TRANSPORTE", nombre = "Pasaje", costoCentavos = 100L)
        )
        val resultado = abrirSobre("TRANSPORTE", 0.0, lineas)
        assertEquals(emptyList<SubItemRadiografia>(), resultado)
    }

    @Test
    fun testConsolidarSubItems() {
        // Dos abonos distintos aportan sub-ítems
        val subItemsAbono1 = listOf(
            SubItemRadiografia("INSUMOS", "DTF / impresión", 300L),
            SubItemRadiografia("INSUMOS", "Bolsa empaque", 100L)
        )
        val subItemsAbono2 = listOf(
            SubItemRadiografia("INSUMOS", "DTF / impresión", 200L),
            SubItemRadiografia("INSUMOS", "Bolsa empaque", 100L)
        )

        val todosSubItems = subItemsAbono1 + subItemsAbono2
        val totalConsolidadoUsd = 7.00 // $7.00 total del período

        val consolidado = consolidarSubItems("INSUMOS", totalConsolidadoUsd, todosSubItems)

        assertEquals(2, consolidado.size)
        val dtfItem = consolidado.find { it.nombre == "DTF / impresión" }
        val bolsaItem = consolidado.find { it.nombre == "Bolsa empaque" }

        assertTrue(dtfItem != null)
        assertTrue(bolsaItem != null)

        // DTF tenía 500 / 700 = 5/7 de $7.00 -> $5.00 (500 centavos)
        assertEquals(500L, dtfItem!!.centavos)
        // Bolsa tenía 200 / 700 = 2/7 de $7.00 -> $2.00 (200 centavos)
        assertEquals(200L, bolsaItem!!.centavos)

        val sumaCentavos = consolidado.sumOf { it.centavos }
        assertEquals(700L, sumaCentavos)
    }
}
