package com.example.gestor_deudores

import com.example.gestor_deudores.data.database.Deudor
import com.example.gestor_deudores.ui.home.DuplicadoCoincidencia
import com.example.gestor_deudores.ui.home.FilaCargaRapida
import com.example.gestor_deudores.ui.home.ResultadoCargaRapida
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CargaRapidaTest {

    @Test
    fun testDeteccionDuplicadosPorTelefonoONombre() {
        val deudoresExistentes = listOf(
            Deudor(id = 1, nombre = "Carlos", apellido = "Lopez", cedula = "V1", telf = "04121112233", archivado = false)
        )

        val filasInput = listOf(
            FilaCargaRapida(nombre = "Carlos", apellido = "Lopez", telf = "04121112233", montoPendienteUsd = 40.0),
            FilaCargaRapida(nombre = "Ana", apellido = "Rojas", telf = "04149998877", montoPendienteUsd = 15.0)
        )

        val coincidencias = mutableListOf<DuplicadoCoincidencia>()
        for (fila in filasInput) {
            val coincide = deudoresExistentes.find { d ->
                (d.telf.isNotBlank() && d.telf == fila.telf) ||
                ("${d.nombre} ${d.apellido}".lowercase().trim() == "${fila.nombre} ${fila.apellido}".lowercase().trim())
            }
            if (coincide != null) {
                coincidencias.add(DuplicadoCoincidencia(fila, coincide))
            }
        }

        assertEquals(1, coincidencias.size)
        assertEquals("Carlos", coincidencias[0].filaInput.nombre)
        assertEquals(1, coincidencias[0].deudorExistente.id)
    }

    @Test
    fun testResultadoExitoSinDuplicados() {
        val deudoresExistentes = emptyList<Deudor>()
        val filasInput = listOf(
            FilaCargaRapida(nombre = "Pedro", telf = "04245556677", montoPendienteUsd = 80.0)
        )

        val coincidencias = mutableListOf<DuplicadoCoincidencia>()
        for (fila in filasInput) {
            val coincide = deudoresExistentes.find { d ->
                (d.telf.isNotBlank() && d.telf == fila.telf)
            }
            if (coincide != null) {
                coincidencias.add(DuplicadoCoincidencia(fila, coincide))
            }
        }

        assertTrue("No debe haber duplicados", coincidencias.isEmpty())
    }
}
