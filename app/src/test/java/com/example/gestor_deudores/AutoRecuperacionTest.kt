package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.PlantillaCotizacion
import com.example.gestor_deudores.data.utils.LineaCostoUnitaria
import com.example.gestor_deudores.ui.pedidos.ArticuloPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AutoRecuperacionTest {

    @Test
    fun testBusquedaInteligentePlantillaPorNombre() {
        val plantilla1 = PlantillaCotizacion(id = 1, nombrePlantilla = "Franela Sublimada", precioPaquetePieza = 39.0, monedaPaquetePieza = "USD", cantidadPaquetePieza = 10, precioPaqueteEmpaque = 0.0, monedaPaqueteEmpaque = "USD", cantidadPaqueteEmpaque = 1, precioPaquetePapel = 0.0, monedaPaquetePapel = "USD", cantidadPaquetePapel = 1, precioTotalDtf = 0.0, monedaDtf = "USD", rendimientoDtf = 1, costoTransporte = 0.0, monedaTransporte = "USD", rendimientoTransporte = 1, costoDiseno = 0.0, monedaDiseno = "USD", rendimientoDiseno = 1, costoExtra = 0.0, monedaExtra = "USD", rendimientoExtra = 1, porcentajeOperativo = 0f, porcentajeGanancia = 40f)
        val plantilla2 = PlantillaCotizacion(id = 2, nombrePlantilla = "Taza Blanca 11oz", precioPaquetePieza = 45.0, monedaPaquetePieza = "USD", cantidadPaquetePieza = 36, precioPaqueteEmpaque = 0.0, monedaPaqueteEmpaque = "USD", cantidadPaqueteEmpaque = 1, precioPaquetePapel = 0.0, monedaPaquetePapel = "USD", cantidadPaquetePapel = 1, precioTotalDtf = 0.0, monedaDtf = "USD", rendimientoDtf = 1, costoTransporte = 0.0, monedaTransporte = "USD", rendimientoTransporte = 1, costoDiseno = 0.0, monedaDiseno = "USD", rendimientoDiseno = 1, costoExtra = 0.0, monedaExtra = "USD", rendimientoExtra = 1, porcentajeOperativo = 0f, porcentajeGanancia = 40f)

        val plantillas = listOf(plantilla1, plantilla2)

        // Artículo legacy sin plantillaId pero con producto = "Franela Sublimada"
        val artLegacy = ArticuloPedido(
            producto = "Franela Sublimada",
            plantillaId = null,
            costoPiezaBaseUnitario = 3.90,
            nombrePiezaBase = "Franela Sublimada"
        )

        val prodNombre = artLegacy.producto.trim()
        val pCoincidente = plantillas.find { p ->
            p.nombrePlantilla.contains(prodNombre, ignoreCase = true) || prodNombre.contains(p.nombrePlantilla, ignoreCase = true)
        }

        assertNotNull(pCoincidente)
        assertEquals(1, pCoincidente!!.id)
        assertEquals("Franela Sublimada", pCoincidente.nombrePlantilla)
    }

    @Test
    fun testRecuperacionDirectaDesdeLineasGuardadasEnJson() {
        val lineasEnJson = listOf(
            LineaCostoUnitaria(sobre = "MATERIAL", nombre = "Taza Blanca 11oz", costoUnitarioSinRedondearUsd = 1.25),
            LineaCostoUnitaria(sobre = "INSUMOS", nombre = "Caja Empaque", costoUnitarioSinRedondearUsd = 0.10)
        )

        val art = ArticuloPedido(
            producto = "Taza 11oz",
            costoPiezaBaseUnitario = 1.25,
            costoInsumosUnitario = 0.10,
            lineasCostoUnitarias = lineasEnJson
        )

        val lineasMaterial = art.lineasCostoUnitarias.filter { it.sobre == "MATERIAL" }
        val lineasInsumos = art.lineasCostoUnitarias.filter { it.sobre == "INSUMOS" }

        assertEquals(1, lineasMaterial.size)
        assertEquals("Taza Blanca 11oz", lineasMaterial[0].nombre)
        assertEquals(1.25, lineasMaterial[0].costoUnitarioSinRedondearUsd, 0.001)

        assertEquals(1, lineasInsumos.size)
        assertEquals("Caja Empaque", lineasInsumos[0].nombre)
        assertEquals(0.10, lineasInsumos[0].costoUnitarioSinRedondearUsd, 0.001)
    }
}
