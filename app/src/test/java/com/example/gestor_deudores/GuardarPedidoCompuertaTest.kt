package com.example.gestor_deudores

import com.example.gestor_deudores.data.utils.LineaCostoUnitaria
import com.example.gestor_deudores.data.utils.redondear2
import com.example.gestor_deudores.data.utils.repartirProporcional
import com.example.gestor_deudores.ui.pedidos.ArticuloPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GuardarPedidoCompuertaTest {

    @Test
    fun testCompuertaTolerancia6MilesimasPasa() {
        // Un artículo cuyas líneas desglosadas suman 3.90 USD (exactamente igual a costoPiezaBaseUnitario)
        val lineas = listOf(
            LineaCostoUnitaria(sobre = "MATERIAL", nombre = "Franela Oversize", costoUnitarioSinRedondearUsd = 3.90)
        )
        val art = ArticuloPedido(
            producto = "Franela DTF",
            costoPiezaBaseUnitario = 3.90,
            lineasCostoUnitarias = lineas
        )

        val sumaUnitarias = lineas.filter { it.sobre == "MATERIAL" }.sumOf { it.costoUnitarioSinRedondearUsd }
        val diferencia = abs(sumaUnitarias.redondear2() - art.costoPiezaBaseUnitario)

        assertTrue("Debe pasar la compuerta con diferencia <= 0.006", diferencia <= 0.006)
    }

    @Test
    fun testCompuertaTolerancia6MilesimasFallaYGeneraSinDetalle() {
        // Un artículo donde las líneas desglosadas no cuadran (suma 2.00 vs target 5.00)
        val lineasDudosas = listOf(
            LineaCostoUnitaria(sobre = "MATERIAL", nombre = "Material Incompleto", costoUnitarioSinRedondearUsd = 2.00)
        )
        val art = ArticuloPedido(
            producto = "Producto Raro",
            costoPiezaBaseUnitario = 5.00,
            lineasCostoUnitarias = lineasDudosas
        )

        val sumaUnitarias = lineasDudosas.filter { it.sobre == "MATERIAL" }.sumOf { it.costoUnitarioSinRedondearUsd }
        val diferencia = abs(sumaUnitarias.redondear2() - art.costoPiezaBaseUnitario)

        assertFalse("No debe pasar la compuerta si la diferencia es > 0.006", diferencia <= 0.006)
    }

    @Test
    fun testRepartoCentavosExactosPedidoCompletoMultiplesArticulos() {
        // Pedido de 2 artículos
        // Art 1: 10 piezas x $3.90 = $39.00 (3900 centavos)
        // Art 2: 5 piezas x $2.00 = $10.00 (1000 centavos)
        val totalCentavosPedido = 4900L // $49.00 total material

        val pesos = listOf(3900L, 1000L)
        val centavosRepartidos = repartirProporcional(totalCentavosPedido, pesos)

        assertEquals(2, centavosRepartidos.size)
        assertEquals(3900L, centavosRepartidos[0])
        assertEquals(1000L, centavosRepartidos[1])
        assertEquals(totalCentavosPedido, centavosRepartidos.sum())
    }
}
