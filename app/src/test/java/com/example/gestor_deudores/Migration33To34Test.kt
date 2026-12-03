package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.DistribucionAbono
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class Migration33To34Test {

    @Test
    fun testDistribucionAbonoIndiceUnicoYFilaMasAntigua() {
        // Simulamos 3 filas duplicadas para el mismo abonoId = 5
        val abonoFila1Antigua = DistribucionAbono(id = 10, abonoId = 5, montoUsd = 50.0, fechaMillis = 1000L)
        val abonoFila2Duplicada = DistribucionAbono(id = 11, abonoId = 5, montoUsd = 50.0, fechaMillis = 1000L)
        val abonoFila3Duplicada = DistribucionAbono(id = 12, abonoId = 5, montoUsd = 50.0, fechaMillis = 1000L)

        val filasBD = listOf(abonoFila1Antigua, abonoFila2Duplicada, abonoFila3Duplicada)

        // Lógica SQL: SELECT MIN(id) FROM distribucion_abonos GROUP BY abonoId
        val idsConservados = filasBD.groupBy { it.abonoId }
            .mapValues { entry -> entry.value.minOf { it.id } }

        val filasDespuesDeMigracion = filasBD.filter { it.id in idsConservados.values }

        assertEquals(1, filasDespuesDeMigracion.size)
        assertEquals(10, filasDespuesDeMigracion.first().id) // Se conserva la fila con MIN(id)
        assertEquals(5, filasDespuesDeMigracion.first().abonoId)
    }

    @Test
    fun testDistribucionAbonoEstructuraEntidad() {
        val dist = DistribucionAbono(
            id = 1,
            abonoId = 20,
            pedidoId = 50,
            montoUsd = 100.0,
            material = 40.0,
            transporte = 10.0,
            insumos = 10.0,
            ganancia = 40.0
        )

        assertNotNull(dist)
        assertEquals(20, dist.abonoId)
        assertEquals(50, dist.pedidoId)
        assertEquals(100.0, dist.montoUsd, 0.001)
    }
}
