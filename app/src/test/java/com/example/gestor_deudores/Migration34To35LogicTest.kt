package com.example.gestor_deudores

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Migration34To35LogicTest {

    @Test
    fun testRellenoPedidoIdLogica() {
        // Simulando los datos leídos de SQLite durante la migración
        val pedidos = listOf(
            mapOf("id" to 100, "deudorId" to 1, "totalUsd" to 50.0),
            mapOf("id" to 101, "deudorId" to 1, "totalUsd" to 30.0)
        )
        val abonosToPedido = mapOf(12 to 100)

        val deudasPreMigracion = listOf(
            mapOf("id" to 10, "idDeudor" to 1, "tipo" to "CARGO", "descripcion" to "Este es el Pedido #100", "montoInicial" to 50.0),
            mapOf("id" to 11, "idDeudor" to 1, "tipo" to "CARGO", "descripcion" to "Venta directa", "montoInicial" to 30.0),
            mapOf("id" to 12, "idDeudor" to 1, "tipo" to "ABONO", "descripcion" to "Abono", "montoInicial" to 0.0),
            mapOf("id" to 13, "idDeudor" to 1, "tipo" to "CARGO", "descripcion" to "Venta rara", "montoInicial" to 999.0)
        )

        val resultados = mutableMapOf<Int, Int?>()

        // Ejecutar misma lógica de MIGRATION_34_35
        for (deuda in deudasPreMigracion) {
            val deudaId = deuda["id"] as Int
            val idDeudor = deuda["idDeudor"] as Int
            val tipo = deuda["tipo"] as String
            val desc = deuda["descripcion"] as String
            val montoInicial = deuda["montoInicial"] as Double

            var pedidoIdAsignado: Int? = null

            if (tipo == "CARGO") {
                val regex = Regex("""Pedido #(\d+)""")
                val match = regex.find(desc)
                if (match != null) {
                    val extractedId = match.groupValues[1].toIntOrNull()
                    val isValid = pedidos.any { it["id"] as Int == extractedId && it["deudorId"] as Int == idDeudor }
                    if (isValid) pedidoIdAsignado = extractedId
                }

                if (pedidoIdAsignado == null) {
                    val coincidencias = pedidos.filter {
                        it["deudorId"] as Int == idDeudor && Math.abs((it["totalUsd"] as Double) - montoInicial) < 0.005
                    }
                    if (coincidencias.size == 1) {
                        pedidoIdAsignado = coincidencias[0]["id"] as Int
                    }
                }
            } else if (tipo == "ABONO") {
                pedidoIdAsignado = abonosToPedido[deudaId]
            }

            resultados[deudaId] = pedidoIdAsignado
        }

        assertEquals("Debe asignarse por regex de texto", 100, resultados[10])
        assertEquals("Debe asignarse por coincidencia única de monto", 101, resultados[11])
        assertEquals("Debe asignarse por mapa de distribucion_abonos", 100, resultados[12])
        assertNull("No tiene coincidencias", resultados[13])
    }
}
