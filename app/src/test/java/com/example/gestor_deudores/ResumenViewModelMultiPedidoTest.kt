package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.PedidoCostoLinea
import com.example.gestor_deudores.data.utils.abrirSobre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumenViewModelMultiPedidoTest {

    @Test
    fun testCombinacionLineasMultiplesPedidosMismoCliente() {
        // Pedido 1: Franela (pedidoId = 10)
        val lineasPedido1 = listOf(
            PedidoCostoLinea(pedidoId = 10, sobre = "MATERIAL", nombre = "Franela Algodón 100%", costoCentavos = 400L),
            PedidoCostoLinea(pedidoId = 10, sobre = "TRANSPORTE", nombre = "Impresión Metro DTF", costoCentavos = 142L)
        )

        // Pedido 2: Taza (pedidoId = 11)
        val lineasPedido2 = listOf(
            PedidoCostoLinea(pedidoId = 11, sobre = "MATERIAL", nombre = "Taza Blanca 11oz", costoCentavos = 125L),
            PedidoCostoLinea(pedidoId = 11, sobre = "INSUMOS", nombre = "Caja / Empaque Individual", costoCentavos = 10L)
        )

        // Al combinar los orderIds [10, 11] del mismo cliente
        val lineasCombinadasCliente = lineasPedido1 + lineasPedido2
        val orderIdsCliente = listOf(10, 11)

        val lineasFiltradas = lineasCombinadasCliente.filter { it.pedidoId in orderIdsCliente }

        val subItemsMaterial = abrirSobre("MATERIAL", 5.25, lineasFiltradas)

        assertEquals(2, subItemsMaterial.size)
        assertTrue(subItemsMaterial.any { it.nombre == "Franela Algodón 100%" })
        assertTrue(subItemsMaterial.any { it.nombre == "Taza Blanca 11oz" })
        assertEquals(525L, subItemsMaterial.sumOf { it.centavos })
    }
}
